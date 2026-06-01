package com.cardio.gemma.processor

import android.graphics.Bitmap
import android.graphics.Color

class ColorDopplerProcessor {
    init {
        System.loadLibrary("dover_solver")
    }

    external fun computeDopplerFeatures(rgbPixels: IntArray, width: Int, height: Int): FloatArray

    fun computeFeatures(bitmap: Bitmap): FloatArray {
        val resized = Bitmap.createScaledBitmap(bitmap, 128, 128, true)
        val pixels = IntArray(resized.width * resized.height)
        resized.getPixels(pixels, 0, resized.width, 0, 0, resized.width, resized.height)

        val intensity = pixels.map { pixel ->
            val r = Color.red(pixel)
            val g = Color.green(pixel)
            val b = Color.blue(pixel)
            (r + g + b) / 3.0f
        }

        val basicFeatures = floatArrayOf(
            intensity.average().toFloat(),
            intensity.maxOrNull() ?: 0f,
            intensity.minOrNull() ?: 0f,
            intensity.map { (it - intensity.average()).let { d -> d * d } }.average().toFloat()
        )

        val nativeFeatures = computeDopplerFeatures(pixels, resized.width, resized.height)
        return basicFeatures + nativeFeatures
    }
}
