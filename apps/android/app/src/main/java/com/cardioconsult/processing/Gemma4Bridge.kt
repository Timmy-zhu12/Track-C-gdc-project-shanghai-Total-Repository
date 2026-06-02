package com.cardioconsult.processing

import android.content.Context
import android.graphics.Bitmap
import java.io.File

data class Gemma4ModelStatus(
    val ready: Boolean,
    val mode: String,
    val detail: String,
    val modelPath: String? = null
)

object Gemma4Bridge {
    const val PRIMARY_MODEL = "gemma-4-4b-it.task"
    const val LEGACY_TASK_MODEL = "gemma-4-4b-it-litert.task"
    const val LITERT_LM_MODEL = "gemma-4-4b-it.litertlm"
    private const val MEDIAPIPE_LLM_CLASS =
        "com.google.mediapipe.tasks.genai.llminference.LlmInference"
    private const val MEDIAPIPE_OPTIONS_CLASS =
        "com.google.mediapipe.tasks.genai.llminference.LlmInference\$LlmInferenceOptions"
    private val supportedModelExtensions = setOf("task", "litertlm", "tflite")

    @Volatile
    private var lastRuntimeError: String? = null

    fun status(context: Context): Gemma4ModelStatus {
        val model = findModelFile(context)
        val mediaPipeReady = hasMediaPipeTasksGenAi()
        return when {
            model != null && mediaPipeReady -> Gemma4ModelStatus(
                ready = true,
                mode = "Gemma4 4B via MediaPipe Tasks / LiteRT",
                detail = "Using on-device model ${model.name}. ${lastRuntimeError?.let { "Last runtime fallback: $it" } ?: "LLM reports are generated locally on device."}",
                modelPath = model.absolutePath
            )
            model != null -> Gemma4ModelStatus(
                ready = false,
                mode = "Gemma4 4B model found, MediaPipe runtime unavailable",
                detail = "Found ${model.name}, but com.google.mediapipe:tasks-genai is not available at runtime. Rebuild the APK after dependency sync.",
                modelPath = model.absolutePath
            )
            mediaPipeReady -> Gemma4ModelStatus(
                ready = false,
                mode = "MediaPipe Tasks / LiteRT ready, model missing",
                detail = "Place a Gemma4-compatible .task or .litertlm model under app files/models, external files/models, or push it to /data/local/tmp/llm/."
            )
            else -> Gemma4ModelStatus(
                ready = false,
                mode = "Local rule fallback",
                detail = "MediaPipe Tasks GenAI runtime or model file is missing. The app remains runnable with deterministic edge-feature rules."
            )
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun generateDiagnosisOrNull(
        context: Context,
        prompt: String,
        compositeBitmap: Bitmap
    ): String? {
        val status = status(context)
        val modelPath = status.modelPath ?: return null
        if (!status.ready) return null
        return runMediaPipeTextInference(context, modelPath, prompt)
            ?.takeIf { it.isNotBlank() }
    }

    private fun findModelFile(context: Context): File? {
        val externalModels = context.getExternalFilesDir(null)?.let { File(it, "models") }
        val roots = listOfNotNull(
            File(context.filesDir, "models"),
            externalModels,
            File("/data/local/tmp/llm")
        )
        val preferredNames = listOf(PRIMARY_MODEL, LEGACY_TASK_MODEL, LITERT_LM_MODEL, "model.task")
        for (root in roots) {
            for (name in preferredNames) {
                val candidate = File(root, name)
                if (candidate.isFile) return candidate
            }
        }
        return roots
            .asSequence()
            .filter { it.isDirectory }
            .flatMap { root -> root.walkTopDown().maxDepth(2).filter { it.isFile } }
            .filter { it.extension.lowercase() in supportedModelExtensions }
            .sortedWith(compareByDescending<File> { it.name.contains("gemma", ignoreCase = true) }.thenBy { it.name })
            .firstOrNull()
    }

    private fun hasMediaPipeTasksGenAi(): Boolean =
        runCatching { Class.forName(MEDIAPIPE_LLM_CLASS) }.isSuccess

    private fun runMediaPipeTextInference(
        context: Context,
        modelPath: String,
        prompt: String
    ): String? {
        return try {
            val llmClass = Class.forName(MEDIAPIPE_LLM_CLASS)
            val optionsClass = Class.forName(MEDIAPIPE_OPTIONS_CLASS)
            val builder = optionsClass.getMethod("builder").invoke(null)
                ?: throw IllegalStateException("MediaPipe LlmInferenceOptions.builder() returned null")
            invokeBuilder(builder, "setModelPath", String::class.java, modelPath)
            invokeBuilder(builder, "setMaxTokens", Int::class.javaPrimitiveType!!, 768)
            invokeBuilder(builder, "setMaxTopK", Int::class.javaPrimitiveType!!, 40)
                ?: invokeBuilder(builder, "setTopK", Int::class.javaPrimitiveType!!, 40)
            invokeBuilder(builder, "setTemperature", Float::class.javaPrimitiveType!!, 0.15f)
            val options = builder.javaClass.getMethod("build").invoke(builder)
            val inference = llmClass
                .getMethod("createFromOptions", Context::class.java, optionsClass)
                .invoke(null, context.applicationContext, options)
            try {
                val result = llmClass
                    .getMethod("generateResponse", String::class.java)
                    .invoke(inference, prompt) as? String
                lastRuntimeError = null
                result
            } finally {
                (inference as? AutoCloseable)?.close()
            }
        } catch (error: Throwable) {
            lastRuntimeError = error.cause?.message ?: error.message ?: error.javaClass.simpleName
            null
        }
    }

    private fun invokeBuilder(
        builder: Any,
        methodName: String,
        valueType: Class<*>,
        value: Any
    ): Any? {
        return runCatching {
            builder.javaClass.getMethod(methodName, valueType).invoke(builder, value)
        }.getOrNull()
    }
}
