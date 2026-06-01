package com.cardioconsult.processing

import android.graphics.Bitmap

data class FlowField(
    val vx: FloatArray,
    val vy: FloatArray,
    val confidence: FloatArray,
    val width: Int,
    val height: Int
)

data class BModeAnalysis(
    val enhancedBitmap: Bitmap,
    val features: FloatArray,
    val summary: String
)

data class DopplerAnalysis(
    val flowField: FlowField,
    val features: FloatArray,
    val summary: String
)

data class EdgeProcessingResult(
    val bModeAnalysis: BModeAnalysis,
    val dopplerAnalysis: DopplerAnalysis,
    val compositeBitmap: Bitmap,
    val featureVector: FloatArray,
    val summary: String,
    val studyAnalysis: StudyAnalysis? = null
)
