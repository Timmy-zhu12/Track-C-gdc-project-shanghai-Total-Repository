package com.cardioconsult.processing

import android.content.Context
import android.graphics.Bitmap
import java.io.File

data class Gemma4ModelStatus(
    val ready: Boolean,
    val mode: String,
    val detail: String
)

object Gemma4Bridge {
    const val TEXT_MODEL = "gemma-4-4b-it-Q4_K_M.gguf"
    const val VISION_PROJECTOR = "gemma-4-4b-mmproj-Q4_0.gguf"

    fun status(context: Context): Gemma4ModelStatus {
        val modelDir = File(context.filesDir, "models")
        val text = File(modelDir, TEXT_MODEL)
        val projector = File(modelDir, VISION_PROJECTOR)
        return if (text.exists() && projector.exists()) {
            Gemma4ModelStatus(
                ready = false,
                mode = "Gemma4 4B GGUF detected, native backend pending",
                detail = "Found ${text.name} and ${projector.name}. This build keeps the JNI backend disabled so the APK remains runnable without NDK/llama.cpp."
            )
        } else {
            Gemma4ModelStatus(
                ready = false,
                mode = "Gemma4 4B edge stub",
                detail = "Place $TEXT_MODEL and $VISION_PROJECTOR under app internal files/models for the future native backend."
            )
        }
    }

    fun generateDiagnosisOrNull(
        context: Context,
        prompt: String,
        compositeBitmap: Bitmap
    ): String? {
        val status = status(context)
        return if (status.ready) {
            null
        } else {
            null
        }
    }
}
