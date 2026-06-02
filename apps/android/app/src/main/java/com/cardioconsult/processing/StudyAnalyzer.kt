package com.cardioconsult.processing

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LoadedStudyImage(
    val displayName: String,
    val frameIndex: Int,
    val bitmap: Bitmap,
    val sourceType: String,
    val metadata: Map<String, String> = emptyMap()
) {
    val displayLabel: String
        get() = if (frameIndex > 0) "$displayName#$frameIndex" else displayName
}

data class FrameAnalysis(
    val loaded: LoadedStudyImage,
    val view: String,
    val phase: String,
    val chamberAreaProxy: Float,
    val hasColorDoppler: Boolean,
    val bModeFeatures: FloatArray,
    val flowFeatures: FloatArray,
    val notes: String = ""
)

data class StudyAnalysis(
    val frames: List<FrameAnalysis>,
    val viewCount: Int,
    val inputCount: Int,
    val systoleCount: Int,
    val diastoleCount: Int,
    val meanBMode: FloatArray,
    val meanFlow: FloatArray,
    val contractilityProxy: Float,
    val contractilityFractionProxy: Float,
    val coverageWarning: String,
    val featureSummary: String
) {
    fun compactFeatureText(): String {
        val b = meanBMode.joinToString(", ") { "%.4f".format(it) }
        val f = meanFlow.joinToString(", ") { "%.4f".format(it) }
        return "views=$viewCount, files_or_frames=$inputCount, systole=$systoleCount, " +
            "diastole=$diastoleCount, contractility_proxy=${"%.4f".format(contractilityProxy)}, " +
            "contractility_fraction_proxy=${"%.4f".format(contractilityFractionProxy)}\n" +
            "B-mode mean features=[$b]\nDoppler mean features=[$f]"
    }
}

object StudyAnalyzer {
    private const val STUDY_SIZE = 256

    private val standardViews = listOf(
        "PLAX" to listOf("plax", "parasternal_long", "long_axis", "左室长轴", "胸骨旁长轴"),
        "PSAX-AV" to listOf("psax_av", "aortic_valve", "short_axis_av", "主动脉瓣短轴"),
        "PSAX-MV" to listOf("psax_mv", "mitral", "二尖瓣短轴"),
        "PSAX-PM" to listOf("psax_pm", "papillary", "乳头肌短轴"),
        "PSAX-APEX" to listOf("psax_apex", "apex_short", "心尖短轴"),
        "A4C" to listOf("a4c", "apical_4", "four_chamber", "4ch", "4_chamber", "心尖四腔"),
        "A5C" to listOf("a5c", "apical_5", "five_chamber", "心尖五腔"),
        "A2C" to listOf("a2c", "apical_2", "two_chamber", "2ch", "2_chamber", "心尖二腔"),
        "A3C" to listOf("a3c", "apical_3", "three_chamber", "心尖三腔"),
        "SUBCOSTAL-4C" to listOf("subcostal", "subxiphoid", "剑突下", "肋下"),
        "IVC" to listOf("ivc", "下腔静脉"),
        "SUPRASTERNAL" to listOf("suprasternal", "arch", "胸骨上窝", "主动脉弓")
    )

    fun analyze(images: List<LoadedStudyImage>): StudyAnalysis {
        require(images.isNotEmpty()) { "No input images were loaded" }

        val provisional = images.map { image ->
            val gray = image.bitmap.toGrayMatrix(STUDY_SIZE, STUDY_SIZE)
            val bMode = bModeFeatures(gray)
            val flow = FlowFeatureExtractor.computeFlowFeatures(
                ImagePreprocessor.colorDopplerToVectorField(image.bitmap)
            )
            FrameAnalysis(
                loaded = image,
                view = detectView(image.displayName),
                phase = phaseFromName(image.displayName),
                chamberAreaProxy = chamberAreaProxy(gray),
                hasColorDoppler = flow.getOrElse(4) { 0f } > 0.015f,
                bModeFeatures = bMode,
                flowFeatures = flow
            )
        }

        val frames = assignPhases(provisional)
        val views = frames.map { it.view }.toSet()
        val systole = frames.count { it.phase == "systole" }
        val diastole = frames.count { it.phase == "diastole" }
        val meanB = meanFeatures(frames.map { it.bModeFeatures }, 14)
        val meanF = meanFeatures(frames.map { it.flowFeatures }, 10)
        val contractility = computeContractilityProxy(frames)
        val contractilityFraction = computeContractilityFractionProxy(frames)
        val warning = when {
            views.size > 12 -> "输入超过 12 个体位标签，已按全部文件聚合；建议按标准 12 体位整理。"
            views.size < 2 -> "体位覆盖较少，输出只能作为极低置信度的疑似描述。"
            else -> ""
        }
        val summary = buildFeatureSummary(frames, meanB, meanF, contractility, contractilityFraction, warning)

        return StudyAnalysis(
            frames = frames,
            viewCount = views.size,
            inputCount = images.size,
            systoleCount = systole,
            diastoleCount = diastole,
            meanBMode = meanB,
            meanFlow = meanF,
            contractilityProxy = contractility,
            contractilityFractionProxy = contractilityFraction,
            coverageWarning = warning,
            featureSummary = summary
        )
    }

    fun toEdgeProcessingResult(study: StudyAnalysis): EdgeProcessingResult {
        val bFrame = study.frames.firstOrNull { !it.hasColorDoppler } ?: study.frames.first()
        val dFrame = study.frames.firstOrNull { it.hasColorDoppler } ?: study.frames.last()
        val previewBMode = ImagePreprocessor.analyzeBMode(bFrame.loaded.bitmap)
        val previewDoppler = ImagePreprocessor.analyzeDoppler(dFrame.loaded.bitmap)
        val bMode = BModeAnalysis(
            enhancedBitmap = previewBMode.enhancedBitmap,
            features = study.meanBMode,
            summary = "B-mode mean features across ${study.inputCount} files/frames: edgeDensity=${study.meanBMode[5].format3()}, entropy=${study.meanBMode[6].format3()}, chamberProxy=${study.meanBMode[9].format3()}."
        )
        val doppler = DopplerAnalysis(
            flowField = previewDoppler.flowField,
            features = study.meanFlow,
            summary = "Color Doppler mean features across ${study.inputCount} files/frames: activeRatio=${study.meanFlow[4].format3()}, turbulence=${study.meanFlow[5].format3()}, vorticity=${study.meanFlow[8].format3()}."
        )
        val composite = ImagePreprocessor.createComposite(bMode.enhancedBitmap, previewDoppler.flowField)
        return EdgeProcessingResult(
            bModeAnalysis = bMode,
            dopplerAnalysis = doppler,
            compositeBitmap = composite,
            featureVector = bMode.features + doppler.features,
            summary = study.featureSummary,
            studyAnalysis = study
        )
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

    private fun bModeFeatures(gray: FloatArray): FloatArray {
        val normalized = robustNormalize(gray)
        val dog = differenceOfGaussians(normalized, sigmaSmall = 1.0f, sigmaLarge = 2.0f)
        var mean = 0f
        for (value in normalized) mean += value
        mean /= normalized.size.coerceAtLeast(1)

        var variance = 0f
        var dxMean = 0f
        var dyMean = 0f
        var gradMean = 0f
        var edgePixels = 0
        var count = 0
        val histogram = IntArray(32)

        for (y in 0 until STUDY_SIZE - 1) {
            for (x in 0 until STUDY_SIZE - 1) {
                val index = y * STUDY_SIZE + x
                val value = normalized[index]
                val dx = normalized[index + 1] - value
                val dy = normalized[index + STUDY_SIZE] - value
                val grad = sqrt(dx * dx + dy * dy)
                variance += (value - mean) * (value - mean)
                dxMean += abs(dx)
                dyMean += abs(dy)
                gradMean += grad
                if (grad > 0.12f) edgePixels++
                histogram[(value * (histogram.lastIndex)).roundToInt().coerceIn(histogram.indices)]++
                count++
            }
        }

        val denom = count.coerceAtLeast(1).toFloat()
        val varianceFeature = (variance / denom).coerceIn(0f, 1f)
        val dxFeature = (dxMean / denom).coerceIn(0f, 1f)
        val dyFeature = (dyMean / denom).coerceIn(0f, 1f)
        val gradFeature = (gradMean / denom).coerceIn(0f, 1f)
        val edgeFeature = (edgePixels / denom).coerceIn(0f, 1f)
        val dogMean = dog.average().toFloat().coerceIn(0f, 1f)
        var speckleResidual = 0f
        var dogVariance = 0f
        var leftSum = 0f
        var rightSum = 0f
        var leftCount = 0
        var rightCount = 0
        for (y in 0 until STUDY_SIZE) {
            for (x in 0 until STUDY_SIZE) {
                val index = y * STUDY_SIZE + x
                val v = normalized[index]
                speckleResidual += abs(v - dog[index])
                val dogDiff = dog[index] - dogMean
                dogVariance += dogDiff * dogDiff
                if (x < STUDY_SIZE / 2) {
                    leftSum += v
                    leftCount++
                } else {
                    rightSum += v
                    rightCount++
                }
            }
        }
        val pixelDenom = normalized.size.coerceAtLeast(1).toFloat()
        speckleResidual = (speckleResidual / pixelDenom).coerceIn(0f, 1f)
        dogVariance = dogVariance / pixelDenom
        val contrastGain = (dogVariance / varianceFeature.coerceAtLeast(0.000001f)).coerceIn(0f, 3f)
        val directionalAnisotropy = (abs(dxFeature - dyFeature) / (dxFeature + dyFeature).coerceAtLeast(0.001f)).coerceIn(0f, 1f)
        val leftMean = leftSum / leftCount.coerceAtLeast(1).toFloat()
        val rightMean = rightSum / rightCount.coerceAtLeast(1).toFloat()
        val symmetryProxy = (1f - abs(leftMean - rightMean)).coerceIn(0f, 1f)
        return floatArrayOf(
            mean.coerceIn(0f, 1f),
            varianceFeature,
            dxFeature,
            dyFeature,
            gradFeature,
            edgeFeature,
            histogram.normalizedEntropy(),
            dogMean,
            (dog.count { it > 0.65f }.toFloat() / dog.size.coerceAtLeast(1)).coerceIn(0f, 1f),
            chamberAreaProxy(normalized),
            speckleResidual,
            contrastGain,
            directionalAnisotropy,
            symmetryProxy
        )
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
        val small = gaussianBlur(values, STUDY_SIZE, STUDY_SIZE, sigmaSmall)
        val large = gaussianBlur(values, STUDY_SIZE, STUDY_SIZE, sigmaLarge)
        val dog = FloatArray(values.size) { small[it] - large[it] }
        return robustNormalize(dog)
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

    private fun chamberAreaProxy(gray: FloatArray): Float {
        val x0 = (STUDY_SIZE * 0.12f).roundToInt()
        val x1 = (STUDY_SIZE * 0.88f).roundToInt()
        val y0 = (STUDY_SIZE * 0.18f).roundToInt()
        val y1 = (STUDY_SIZE * 0.86f).roundToInt()
        val cropWidth = (x1 - x0).coerceAtLeast(1)
        val cropHeight = (y1 - y0).coerceAtLeast(1)
        val crop = FloatArray(cropWidth * cropHeight)
        var cursor = 0
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                crop[cursor++] = gray[y * STUDY_SIZE + x]
            }
        }
        val threshold = otsuThreshold(crop)
        val cx = (cropWidth - 1) / 2f
        val cy = (cropHeight - 1) / 2f
        var darkWeighted = 0f
        var weightSum = 0f
        for (y in 0 until cropHeight) {
            for (x in 0 until cropWidth) {
                val radius = sqrt(((y - cy) / cropHeight) * ((y - cy) / cropHeight) + ((x - cx) / cropWidth) * ((x - cx) / cropWidth))
                val weight = (1f - radius * 2.2f).coerceIn(0.15f, 1f)
                if (crop[y * cropWidth + x] < threshold) darkWeighted += weight
                weightSum += weight
            }
        }
        return (darkWeighted / weightSum.coerceAtLeast(0.001f)).coerceIn(0f, 1f)
    }

    private fun otsuThreshold(values: FloatArray): Float {
        val bins = 96
        val hist = IntArray(bins)
        for (value in values) {
            hist[(value.coerceIn(0f, 1f) * (bins - 1)).roundToInt().coerceIn(hist.indices)]++
        }
        val total = hist.sum().coerceAtLeast(1)
        var sumTotal = 0f
        for (i in hist.indices) sumTotal += hist[i] * (i / (bins - 1f))

        var weightBg = 0f
        var sumBg = 0f
        var bestVar = -1f
        var best = 0.25f
        for (i in hist.indices) {
            val count = hist[i].toFloat()
            weightBg += count
            if (weightBg <= 0f) continue
            val weightFg = total - weightBg
            if (weightFg <= 0f) break
            val center = i / (bins - 1f)
            sumBg += count * center
            val meanBg = sumBg / weightBg
            val meanFg = (sumTotal - sumBg) / weightFg
            val between = weightBg * weightFg * (meanBg - meanFg) * (meanBg - meanFg)
            if (between > bestVar) {
                bestVar = between
                best = center
            }
        }
        return best.coerceIn(0.08f, 0.55f)
    }

    private fun IntArray.normalizedEntropy(): Float {
        val total = sum().coerceAtLeast(1).toFloat()
        var entropy = 0f
        for (bin in this) {
            if (bin == 0) continue
            val p = bin / total
            entropy -= p * (ln(p) / ln(2f))
        }
        return (entropy / 5f).coerceIn(0f, 1f)
    }

    private fun assignPhases(frames: List<FrameAnalysis>): List<FrameAnalysis> {
        val out = frames.toMutableList()
        val groups = frames.indices.groupBy { frames[it].view }
        for (indices in groups.values) {
            val unknown = indices.filter { out[it].phase == "unknown" }
            if (indices.size >= 2 && unknown.isNotEmpty()) {
                val ordered = indices.sortedBy { out[it].chamberAreaProxy }
                val first = ordered.first()
                val last = ordered.last()
                if (out[first].phase == "unknown") out[first] = out[first].copy(phase = "systole")
                if (out[last].phase == "unknown") out[last] = out[last].copy(phase = "diastole")
                for (middle in ordered.drop(1).dropLast(1)) {
                    if (out[middle].phase == "unknown") out[middle] = out[middle].copy(phase = "intermediate")
                }
            } else if (indices.size == 1 && out[indices.first()].phase == "unknown") {
                val index = indices.first()
                out[index] = out[index].copy(phase = "unknown_single_frame")
            }
        }
        return out
    }

    private fun computeContractilityProxy(frames: List<FrameAnalysis>): Float {
        val deltas = frames.groupBy { it.view }.mapNotNull { (_, group) ->
            val systolic = group.filter { it.phase == "systole" }.map { it.chamberAreaProxy }
            val diastolic = group.filter { it.phase == "diastole" }.map { it.chamberAreaProxy }
            if (systolic.isNotEmpty() && diastolic.isNotEmpty()) {
                ((diastolic.maxOrNull() ?: 0f) - (systolic.minOrNull() ?: 0f)).coerceAtLeast(0f)
            } else {
                null
            }
        }
        return if (deltas.isEmpty()) 0f else deltas.average().toFloat().coerceIn(0f, 1f)
    }

    private fun computeContractilityFractionProxy(frames: List<FrameAnalysis>): Float {
        val fractions = frames.groupBy { it.view }.mapNotNull { (_, group) ->
            val systolic = group.filter { it.phase == "systole" }.map { it.chamberAreaProxy }
            val diastolic = group.filter { it.phase == "diastole" }.map { it.chamberAreaProxy }
            val ed = diastolic.maxOrNull()
            val es = systolic.minOrNull()
            if (ed != null && es != null && ed > 0.001f) {
                ((ed - es).coerceAtLeast(0f) / ed).coerceIn(0f, 1f)
            } else {
                null
            }
        }
        return if (fractions.isEmpty()) 0f else fractions.average().toFloat().coerceIn(0f, 1f)
    }

    private fun meanFeatures(features: List<FloatArray>, size: Int): FloatArray {
        val mean = FloatArray(size)
        for (feature in features) {
            for (i in 0 until size) mean[i] += feature.getOrElse(i) { 0f }
        }
        val denom = features.size.coerceAtLeast(1).toFloat()
        for (i in mean.indices) mean[i] /= denom
        return mean
    }

    private fun detectView(displayName: String): String {
        val name = displayName.substringBeforeLast('.').lowercase()
        for ((view, keywords) in standardViews) {
            if (keywords.any { name.contains(it.lowercase()) }) return view
        }
        return "UNKNOWN"
    }

    private fun phaseFromName(displayName: String): String {
        val name = displayName.substringBeforeLast('.').lowercase()
        val systoleKeys = listOf("systole", "systolic", "_es", "-es", "endsystole", "end_systole", "收缩")
        val diastoleKeys = listOf("diastole", "diastolic", "_ed", "-ed", "enddiastole", "end_diastole", "舒张")
        return when {
            systoleKeys.any { name.contains(it) } -> "systole"
            diastoleKeys.any { name.contains(it) } -> "diastole"
            else -> "unknown"
        }
    }

    private fun buildFeatureSummary(
        frames: List<FrameAnalysis>,
        meanB: FloatArray,
        meanF: FloatArray,
        contractility: Float,
        contractilityFraction: Float,
        warning: String
    ): String {
        val views = frames.map { it.view }.toSet().sorted().joinToString(", ")
        val phaseText = frames.take(24).joinToString(", ") {
            "${it.loaded.displayLabel}:${it.phase}/${it.view}"
        }
        return (
            "输入 ${frames.size} 个文件/帧，覆盖体位: $views. " +
                "相位识别: $phaseText. " +
                "收缩-舒张腔室面积代理差值: ${contractility.format3()}; " +
                "contractility_fraction_proxy=${contractilityFraction.format3()}. " +
                "B-mode 边缘密度=${meanB[5].format3()}, 纹理熵=${meanB[6].format3()}; " +
                "Doppler 活跃区比例=${meanF[4].format3()}, 湍流代理=${meanF[5].format3()}, 涡量代理=${meanF[8].format3()}. " +
                warning
            ).trim()
    }

    private fun Float.format3(): String = "%.3f".format(this)
}
