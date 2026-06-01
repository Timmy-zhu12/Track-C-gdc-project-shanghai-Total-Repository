package com.cardioconsult.processing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object ImagePreprocessor {
    private const val ANALYSIS_SIZE = 192

    fun runEdgePipeline(bMode: Bitmap, doppler: Bitmap): EdgeProcessingResult {
        val bModeAnalysis = analyzeBMode(bMode)
        val dopplerAnalysis = analyzeDoppler(doppler)
        val composite = createComposite(bModeAnalysis.enhancedBitmap, dopplerAnalysis.flowField)
        val allFeatures = bModeAnalysis.features + dopplerAnalysis.features
        val summary = "${bModeAnalysis.summary}\n${dopplerAnalysis.summary}"
        return EdgeProcessingResult(
            bModeAnalysis = bModeAnalysis,
            dopplerAnalysis = dopplerAnalysis,
            compositeBitmap = composite,
            featureVector = allFeatures,
            summary = summary
        )
    }

    fun analyzeBMode(bitmap: Bitmap): BModeAnalysis {
        val gray = bitmap.toGrayMatrix(ANALYSIS_SIZE, ANALYSIS_SIZE)
        val normalized = robustNormalize(gray)
        val dog = differenceOfGaussians(normalized, sigmaSmall = 1.0f, sigmaLarge = 2.0f)
        val enhanced = matrixToBitmap(dog)
        val features = extractDifferenceFeatures(normalized, dog)
        val summary = buildString {
            append("B-mode DoG/difference features: ")
            append("mean=${features[0].format3()}, ")
            append("variance=${features[1].format3()}, ")
            append("edgeDensity=${features[4].format3()}, ")
            append("entropy=${features[5].format3()}.")
        }
        return BModeAnalysis(enhanced, features, summary)
    }

    fun analyzeDoppler(bitmap: Bitmap): DopplerAnalysis {
        val field = colorDopplerToVectorField(bitmap, ANALYSIS_SIZE, ANALYSIS_SIZE)
        val features = FlowFeatureExtractor.computeFlowFeatures(field)
        val summary = buildString {
            append("Color Doppler HSV vector features: ")
            append("towards=${features[0].format3()}, ")
            append("away=${features[1].format3()}, ")
            append("meanSpeed=${features[2].format3()}, ")
            append("turbulence=${features[5].format3()}.")
        }
        return DopplerAnalysis(field, features, summary)
    }

    fun extractGldmFeatures(bitmap: Bitmap): FloatArray = analyzeBMode(bitmap).features

    fun colorDopplerToVectorField(bitmap: Bitmap, width: Int = ANALYSIS_SIZE, height: Int = ANALYSIS_SIZE): FlowField {
        val resized = Bitmap.createScaledBitmap(bitmap, width, height, true)
        val pixels = IntArray(width * height)
        resized.getPixels(pixels, 0, width, 0, 0, width, height)

        val hsv = FloatArray(3)
        val vx = FloatArray(pixels.size)
        val vy = FloatArray(pixels.size)
        val confidence = FloatArray(pixels.size)

        for (index in pixels.indices) {
            val pixel = pixels[index]
            Color.RGBToHSV(Color.red(pixel), Color.green(pixel), Color.blue(pixel), hsv)
            val hue = hsv[0]
            val saturation = hsv[1]
            val value = hsv[2]
            val speed = saturation * value
            val theta = dopplerHueToAngle(hue)
            val conf = if (saturation > 0.18f && value > 0.12f) speed else 0f
            vx[index] = conf * cos(theta).toFloat()
            vy[index] = conf * sin(theta).toFloat()
            confidence[index] = conf
        }
        return FlowField(vx = vx, vy = vy, confidence = confidence, width = width, height = height)
    }

    fun createComposite(bModeEnhanced: Bitmap, flow: FlowField): Bitmap {
        val output = Bitmap.createScaledBitmap(bModeEnhanced, flow.width, flow.height, true)
            .copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.6f
            style = Paint.Style.STROKE
        }

        val step = 12
        for (y in step / 2 until flow.height step step) {
            for (x in step / 2 until flow.width step step) {
                val index = y * flow.width + x
                val conf = flow.confidence[index]
                if (conf < 0.16f) continue
                val dx = flow.vx[index] * 9f
                val dy = flow.vy[index] * 9f
                paint.color = if (flow.vx[index] >= 0f) Color.rgb(28, 220, 96) else Color.rgb(255, 78, 78)
                drawArrow(canvas, paint, x.toFloat(), y.toFloat(), x + dx, y + dy)
            }
        }

        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 0, 0, 0)
            style = Paint.Style.FILL
            canvas.drawRect(0f, 0f, flow.width.toFloat(), 18f, this)
            color = Color.WHITE
            textSize = 8.5f
            canvas.drawText("Enhanced B-mode + HSV Doppler vectors", 5f, 12.5f, this)
        }
        return Bitmap.createScaledBitmap(output, 768, 768, true)
    }

    private fun Bitmap.toGrayMatrix(width: Int, height: Int): FloatArray {
        val resized = Bitmap.createScaledBitmap(this, width, height, true)
        val pixels = IntArray(width * height)
        resized.getPixels(pixels, 0, width, 0, 0, width, height)
        return FloatArray(pixels.size) { index ->
            val pixel = pixels[index]
            (0.299f * Color.red(pixel) + 0.587f * Color.green(pixel) + 0.114f * Color.blue(pixel)) / 255f
        }
    }

    private fun robustNormalize(values: FloatArray): FloatArray {
        val sorted = values.copyOf()
        sorted.sort()
        val p2 = sorted[(sorted.lastIndex * 0.02f).roundToInt().coerceIn(sorted.indices)]
        val p98 = sorted[(sorted.lastIndex * 0.98f).roundToInt().coerceIn(sorted.indices)]
        val denom = (p98 - p2).coerceAtLeast(0.001f)
        return FloatArray(values.size) { ((values[it] - p2) / denom).coerceIn(0f, 1f) }
    }

    private fun differenceOfGaussians(values: FloatArray, sigmaSmall: Float, sigmaLarge: Float): FloatArray {
        val small = gaussianBlur(values, ANALYSIS_SIZE, ANALYSIS_SIZE, sigmaSmall)
        val large = gaussianBlur(values, ANALYSIS_SIZE, ANALYSIS_SIZE, sigmaLarge)
        val dog = FloatArray(values.size) { (small[it] - large[it]) }
        val min = dog.minOrNull() ?: 0f
        val max = dog.maxOrNull() ?: 1f
        val denom = (max - min).coerceAtLeast(0.001f)
        return FloatArray(dog.size) { ((dog[it] - min) / denom).coerceIn(0f, 1f) }
    }

    private fun gaussianBlur(input: FloatArray, width: Int, height: Int, sigma: Float): FloatArray {
        val radius = (sigma * 3f).roundToInt().coerceAtLeast(1)
        val kernel = FloatArray(radius * 2 + 1)
        var sum = 0f
        for (i in -radius..radius) {
            val value = kotlin.math.exp(-(i * i) / (2f * sigma * sigma))
            kernel[i + radius] = value
            sum += value
        }
        for (i in kernel.indices) kernel[i] /= sum

        val temp = FloatArray(input.size)
        val output = FloatArray(input.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var acc = 0f
                for (k in -radius..radius) {
                    val xx = (x + k).coerceIn(0, width - 1)
                    acc += input[y * width + xx] * kernel[k + radius]
                }
                temp[y * width + x] = acc
            }
        }
        for (y in 0 until height) {
            for (x in 0 until width) {
                var acc = 0f
                for (k in -radius..radius) {
                    val yy = (y + k).coerceIn(0, height - 1)
                    acc += temp[yy * width + x] * kernel[k + radius]
                }
                output[y * width + x] = acc
            }
        }
        return output
    }

    private fun extractDifferenceFeatures(normalized: FloatArray, dog: FloatArray): FloatArray {
        var mean = 0f
        for (value in normalized) mean += value
        mean /= normalized.size.coerceAtLeast(1)

        var variance = 0f
        var contrast = 0f
        var edgeSum = 0f
        var edgePixels = 0
        var dxAbs = 0f
        var dyAbs = 0f
        var count = 0
        val histogram = IntArray(32)

        for (y in 0 until ANALYSIS_SIZE - 1) {
            for (x in 0 until ANALYSIS_SIZE - 1) {
                val index = y * ANALYSIS_SIZE + x
                val v = normalized[index]
                val dx = normalized[index + 1] - v
                val dy = normalized[index + ANALYSIS_SIZE] - v
                val grad = sqrt(dx * dx + dy * dy)
                variance += (v - mean) * (v - mean)
                contrast += abs(dx) + abs(dy)
                dxAbs += abs(dx)
                dyAbs += abs(dy)
                edgeSum += grad
                if (grad > 0.12f) edgePixels++
                histogram[(v * (histogram.size - 1)).roundToInt().coerceIn(histogram.indices)]++
                count++
            }
        }

        variance /= count.coerceAtLeast(1)
        contrast /= (count.coerceAtLeast(1) * 2f)
        val edgeMean = edgeSum / count.coerceAtLeast(1)
        val edgeDensity = edgePixels.toFloat() / count.coerceAtLeast(1)
        val entropy = histogram.entropy()
        val dogMean = dog.average().toFloat()
        val dogHigh = dog.count { it > 0.65f }.toFloat() / dog.size.coerceAtLeast(1)

        return floatArrayOf(
            mean,
            variance.coerceIn(0f, 1f),
            contrast.coerceIn(0f, 1f),
            edgeMean.coerceIn(0f, 1f),
            edgeDensity.coerceIn(0f, 1f),
            entropy,
            (dxAbs / count.coerceAtLeast(1)).coerceIn(0f, 1f),
            (dyAbs / count.coerceAtLeast(1)).coerceIn(0f, 1f),
            dogMean.coerceIn(0f, 1f),
            dogHigh.coerceIn(0f, 1f)
        )
    }

    private fun IntArray.entropy(): Float {
        val total = sum().coerceAtLeast(1).toFloat()
        var entropy = 0f
        for (bin in this) {
            if (bin == 0) continue
            val p = bin / total
            entropy -= p * (ln(p) / ln(2f))
        }
        return (entropy / 5f).coerceIn(0f, 1f)
    }

    private fun matrixToBitmap(values: FloatArray): Bitmap {
        val bitmap = Bitmap.createBitmap(ANALYSIS_SIZE, ANALYSIS_SIZE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(values.size) {
            val gray = (values[it].coerceIn(0f, 1f) * 255f).roundToInt()
            Color.rgb(gray, gray, gray)
        }
        bitmap.setPixels(pixels, 0, ANALYSIS_SIZE, 0, 0, ANALYSIS_SIZE, ANALYSIS_SIZE)
        return Bitmap.createScaledBitmap(bitmap, 768, 768, true)
    }

    private fun dopplerHueToAngle(hue: Float): Double {
        return when {
            hue <= 240f -> (hue / 240f) * PI
            hue >= 330f -> 0.0
            else -> PI + ((hue - 240f) / 90f) * PI
        }
    }

    private fun drawArrow(canvas: Canvas, paint: Paint, startX: Float, startY: Float, endX: Float, endY: Float) {
        canvas.drawLine(startX, startY, endX, endY, paint)
        val angle = kotlin.math.atan2((endY - startY).toDouble(), (endX - startX).toDouble())
        val head = 3.3
        val left = angle + PI * 0.78
        val right = angle - PI * 0.78
        canvas.drawLine(endX, endY, (endX + head * cos(left)).toFloat(), (endY + head * sin(left)).toFloat(), paint)
        canvas.drawLine(endX, endY, (endX + head * cos(right)).toFloat(), (endY + head * sin(right)).toFloat(), paint)
    }

    private fun Float.format3(): String = "%.3f".format(this)
}
