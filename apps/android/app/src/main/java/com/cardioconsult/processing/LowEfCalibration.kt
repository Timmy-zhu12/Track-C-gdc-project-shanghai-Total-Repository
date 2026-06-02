package com.cardioconsult.processing

import kotlin.math.exp

data class LowEfCalibrationEstimate(
    val probability: Float,
    val threshold: Float,
    val positive: Boolean
) {
    fun compactText(): String =
        "CAMUS low-EF B-mode calibration p=${"%.3f".format(probability)}, threshold=${"%.3f".format(threshold)}"
}

object LowEfCalibration {
    private val means = floatArrayOf(
        0.34399352f, 0.12028906f, 0.02579844f, 0.02456265f,
        0.04021196f, 0.07370821f, 0.70699712f, 0.49542151f,
        0.14808516f, 0.07639643f, 0.07467716f, 1.34123492f,
        0.03363208f, 0.73121202f
    )
    private val scales = floatArrayOf(
        0.03208240f, 0.01302439f, 0.00251580f, 0.00218357f,
        0.00352436f, 0.01549354f, 0.02052623f, 0.00974016f,
        0.00884501f, 0.06189416f, 0.01760972f, 0.13348164f,
        0.01745745f, 0.04175553f
    )
    private val coeffs = floatArrayOf(
        0.62274053f, -0.01384851f, 0.21198497f, -0.23688951f,
        0.19754608f, 0.06130603f, 0.70147846f, 1.48413150f,
        0.20656216f, 0.24487943f, 0.74449719f, 0.48952155f,
        -0.54263168f, 1.00541611f
    )
    private const val intercept = 0.30681758f
    private const val threshold = 0.270f

    fun estimate(study: StudyAnalysis): LowEfCalibrationEstimate {
        var score = intercept
        for (i in coeffs.indices) {
            val value = study.meanBMode.getOrElse(i) { means[i] }
            score += ((value - means[i]) / scales[i].coerceAtLeast(0.000001f)) * coeffs[i]
        }
        val probability = sigmoid(score).coerceIn(0f, 1f)
        return LowEfCalibrationEstimate(probability, threshold, probability >= threshold)
    }

    private fun sigmoid(score: Float): Float {
        return if (score >= 0f) {
            (1.0 / (1.0 + exp(-score.toDouble()))).toFloat()
        } else {
            val z = exp(score.toDouble())
            (z / (1.0 + z)).toFloat()
        }
    }
}
