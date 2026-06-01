package com.cardio.gemma.processor

import android.graphics.Bitmap
import android.graphics.Color

class BModeProcessor {
    fun extractFeatures(bitmap: Bitmap): FloatArray {
        val resized = Bitmap.createScaledBitmap(bitmap, 128, 128, true)
        val gray = IntArray(resized.width * resized.height)
        resized.getPixels(gray, 0, resized.width, 0, 0, resized.width, resized.height)

        val intensities = gray.map { pixel ->
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            (r + g + b) / 3.0f
        }

        return floatArrayOf(
            intensities.average().toFloat(),
            intensities.maxOrNull() ?: 0f,
            intensities.minOrNull() ?: 0f,
            intensities.map { (it - intensities.average()).let { d -> d * d } }.average().toFloat()
        )
    }
}
