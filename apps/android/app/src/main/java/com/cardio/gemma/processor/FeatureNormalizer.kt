package com.cardio.gemma.processor

object FeatureNormalizer {
    fun normalizeBmode(features: FloatArray): FloatArray {
        return features.map { it / 255f }.toFloatArray()
    }

    fun normalizeFlow(features: FloatArray): FloatArray {
        return features.map { it / 255f }.toFloatArray()
    }
}
