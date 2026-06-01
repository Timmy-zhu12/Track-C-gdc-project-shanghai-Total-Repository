package com.cardio.gemma.ml

import android.util.Log
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.mlcore.RunningMode
import com.google.mediapipe.tasks.vision.genai.TextGenerator
import java.io.File

class GemmaInference(modelPath: String) {
    private val generator: TextGenerator

    init {
        val options = TextGenerator.TextGeneratorOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(modelPath).build())
            .setRunningMode(RunningMode.GENERATION)
            .build()
        generator = TextGenerator.createFromOptions(options)
    }

    fun generate(prompt: String): String {
        return try {
            val input = TextGenerator.TextGenerationRequest.builder().setPrompt(prompt).build()
            val result = generator.generate(input)
            result.text
        } catch (exception: Exception) {
            Log.e("GemmaInference", "生成失败", exception)
            "未获取结果"
        }
    }
}
