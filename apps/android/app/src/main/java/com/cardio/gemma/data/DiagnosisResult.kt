package com.cardio.gemma.data

data class DiagnosisResult(
    val bmodeFeatures: List<Float>,
    val flowFeatures: List<Float>,
    val diagnosisText: String,
    val timestamp: Long
)
