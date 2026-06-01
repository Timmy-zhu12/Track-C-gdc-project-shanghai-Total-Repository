package com.cardioconsult.processing

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.sqrt

object FlowFeatureExtractor {
    fun computeFlowFeatures(bitmap: Bitmap): FloatArray {
        return computeFlowFeatures(ImagePreprocessor.colorDopplerToVectorField(bitmap))
    }

    fun computeFlowFeatures(field: FlowField): FloatArray {
        val size = field.width * field.height
        var towards = 0f
        var away = 0f
        var speedSum = 0f
        var signedSum = 0f
        var confidenceSum = 0f
        var active = 0

        for (index in 0 until size) {
            val vx = field.vx[index]
            val vy = field.vy[index]
            val conf = field.confidence[index]
            val speed = sqrt(vx * vx + vy * vy)
            if (conf > 0.05f) {
                active++
                speedSum += speed
                signedSum += vx
                confidenceSum += conf
                if (vx >= 0f) towards += conf else away += conf
            }
        }

        val activeDenom = active.coerceAtLeast(1).toFloat()
        val confidenceDenom = (towards + away).coerceAtLeast(0.001f)
        val meanSpeed = speedSum / activeDenom
        val meanSigned = signedSum / activeDenom
        val activeRatio = active.toFloat() / size.coerceAtLeast(1)
        val meanConfidence = confidenceSum / activeDenom

        var speedVariance = 0f
        var gradientEnergy = 0f
        var divergenceAbs = 0f
        var vorticityAbs = 0f
        var gradientCount = 0

        for (y in 1 until field.height - 1) {
            for (x in 1 until field.width - 1) {
                val index = y * field.width + x
                val speed = sqrt(field.vx[index] * field.vx[index] + field.vy[index] * field.vy[index])
                speedVariance += (speed - meanSpeed) * (speed - meanSpeed)

                val vxRight = field.vx[index + 1]
                val vxLeft = field.vx[index - 1]
                val vxDown = field.vx[index + field.width]
                val vxUp = field.vx[index - field.width]
                val vyRight = field.vy[index + 1]
                val vyLeft = field.vy[index - 1]
                val vyDown = field.vy[index + field.width]
                val vyUp = field.vy[index - field.width]

                val dvxDx = (vxRight - vxLeft) * 0.5f
                val dvyDy = (vyDown - vyUp) * 0.5f
                val dvyDx = (vyRight - vyLeft) * 0.5f
                val dvxDy = (vxDown - vxUp) * 0.5f
                gradientEnergy += sqrt(dvxDx * dvxDx + dvyDy * dvyDy + dvyDx * dvyDx + dvxDy * dvxDy)
                divergenceAbs += abs(dvxDx + dvyDy)
                vorticityAbs += abs(dvyDx - dvxDy)
                gradientCount++
            }
        }

        val gradientDenom = gradientCount.coerceAtLeast(1).toFloat()
        return floatArrayOf(
            (towards / confidenceDenom).coerceIn(0f, 1f),
            (away / confidenceDenom).coerceIn(0f, 1f),
            meanSpeed.coerceIn(0f, 1f),
            ((meanSigned + 1f) * 0.5f).coerceIn(0f, 1f),
            activeRatio.coerceIn(0f, 1f),
            (speedVariance / gradientDenom).coerceIn(0f, 1f),
            (gradientEnergy / gradientDenom).coerceIn(0f, 1f),
            (divergenceAbs / gradientDenom).coerceIn(0f, 1f),
            (vorticityAbs / gradientDenom).coerceIn(0f, 1f),
            meanConfidence.coerceIn(0f, 1f)
        )
    }
}
