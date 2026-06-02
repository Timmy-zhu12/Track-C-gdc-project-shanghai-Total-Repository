package com.cardioconsult.processing

import android.content.Context
import com.cardioconsult.data.DiagnosisReport
import com.cardioconsult.data.PatientMeta
import org.json.JSONObject

object GemmaInference {
    fun runInference(
        context: Context,
        processing: EdgeProcessingResult,
        patientMeta: PatientMeta,
        studyAnalysis: StudyAnalysis? = processing.studyAnalysis
    ): DiagnosisReport {
        val study = studyAnalysis ?: processing.studyAnalysis
        val prompt = buildPrompt(patientMeta, processing, study)
        val modelStatus = Gemma4Bridge.status(context)
        val generated = Gemma4Bridge.generateDiagnosisOrNull(context, prompt, processing.compositeBitmap)
            ?: heuristicGemma4StyleJson(processing, patientMeta, modelStatus.mode, study)
        val json = parseOrFallback(generated, processing, patientMeta, modelStatus.mode, study)

        return DiagnosisReport(
            patientMeta = patientMeta,
            teachingDiagnosis = json.optString("teaching_diagnosis", json.optString("teachingDiagnosis")),
            teachingConfidence = json.optString("teaching_confidence", json.optString("teachingConfidence")),
            echoOpinion = json.optString("echo_opinion", json.optString("echoOpinion")),
            intervOpinion = json.optString("interv_opinion", json.optString("interventionalOpinion")),
            surgeonOpinion = json.optString("surgeon_opinion", json.optString("surgicalOpinion")),
            consensus = json.optString("consensus"),
            flowOverlay = processing.compositeBitmap,
            featureSummary = processing.summary,
            limitations = json.optString("limitations"),
            recommendedNextData = json.optString("recommended_next_data", json.optString("recommendedNextData")),
            modelMode = modelStatus.mode,
            featureVersion = "edge-v4-pc-calibrated-bmode14-lowef",
            bModeFeatures = processing.bModeAnalysis.features.toList(),
            flowFeatures = processing.dopplerAnalysis.features.toList(),
            inputCount = study?.inputCount ?: 0,
            viewCount = study?.viewCount ?: 0,
            systoleCount = study?.systoleCount ?: 0,
            diastoleCount = study?.diastoleCount ?: 0,
            contractilityProxy = study?.contractilityProxy ?: 0f,
            contractilityFractionProxy = study?.contractilityFractionProxy ?: 0f
        )
    }

    private fun buildPrompt(
        patientMeta: PatientMeta,
        processing: EdgeProcessingResult,
        study: StudyAnalysis?
    ): String {
        val judgment = study?.let { classifyTeachingCondition(it) }
        val studyText = study?.let {
            """
            Study aggregation:
            ${it.featureSummary}

            Compact features:
            ${it.compactFeatureText()}
            """.trimIndent()
        } ?: """
            Single-pair edge features:
            ${processing.summary}
        """.trimIndent()

        return """
            You are Gemma4 4B running offline on an Android edge device as a medical-teaching cardiac ultrasound assistant.
            The input is de-identified echocardiography data. It may contain PNG/JPG/BMP frames or uncompressed DICOM/DCOM frames.

            Required task:
            Give one precise teaching-reference disease judgment. The disease name must be specific, for example:
            轻度二尖瓣反流, 轻度三尖瓣反流, 中度二尖瓣反流, 中度三尖瓣反流,
            主动脉瓣轻度狭窄倾向, 轻度主动脉瓣反流, 肺动脉瓣轻度反流,
            左心室收缩功能减低, 节段性室壁运动异常, 未见明确心脏超声异常.

            If the local rule engine has a prior label, use it unless you have a stronger reason:
            ${judgment?.label ?: "no prior label"}

            De-identified patient metadata:
            study_id=${patientMeta.studyId}
            patient_id=${patientMeta.patientId}
            exam_date=${patientMeta.date}
            source=${patientMeta.source}

            $studyText

            Respond ONLY as JSON with keys:
            teaching_diagnosis, teaching_confidence, echo_opinion, interv_opinion,
            surgeon_opinion, consensus, limitations, recommended_next_data.

            Required safety rule:
            Say this is for medical teaching/reference only and not clinical diagnosis, treatment advice, or a doctor's order.
        """.trimIndent()
    }

    private fun heuristicGemma4StyleJson(
        processing: EdgeProcessingResult,
        patientMeta: PatientMeta,
        modelMode: String,
        study: StudyAnalysis?
    ): String {
        val judgment = study?.let { classifyTeachingCondition(it) } ?: classifySinglePair(processing)
        val diagnosisParagraph = study?.let { heuristicDiagnosis(it) }
            ?: "教学参考病症判断：${judgment.label}。当前仅有手动输入图像对，系统基于 B-mode 差分矩阵与 Color Doppler HSV 血流向量代理给出低置信度参考；该结论仅用于医学教学和算法演示，不作为临床最终诊断、治疗建议或医嘱。"
        val flow = processing.dopplerAnalysis.features
        val bMode = processing.bModeAnalysis.features
        val flowOpinion = "教学参考血流意见：Color Doppler 活跃区比例 ${flow.getOrElse(4) { 0f }.format3()}，湍流代理 ${flow.getOrElse(5) { 0f }.format3()}，涡量代理 ${flow.getOrElse(8) { 0f }.format3()}；当前输出为 $modelMode 的本地规则后备，不替代正式定量 Doppler 测量。"
        val structureOpinion = "教学参考结构意见：B-mode 边缘密度 ${bMode.getOrElse(5) { 0f }.format3()}，纹理熵 ${bMode.getOrElse(6) { 0f }.format3()}，腔室面积代理 ${bMode.getOrElse(9) { 0f }.format3()}；需结合完整标准切面和连续动态帧复核。"

        return JSONObject()
            .put("teaching_diagnosis", judgment.label)
            .put("teaching_confidence", judgment.confidence)
            .put("echo_opinion", "$diagnosisParagraph $structureOpinion")
            .put("interv_opinion", flowOpinion)
            .put("surgeon_opinion", "教学参考外科视角：当前证据不足以支持任何手术规划，只能作为课堂讨论和算法演示材料；若需进入治疗决策，必须补充标准化测量、完整 DICOM 标尺、病史体征与超声医师正式报告。")
            .put("consensus", diagnosisParagraph)
            .put("limitations", "局限性：体位数量、DICOM 标尺、ECG 相位、连续 cine 时间轴、探头角度、彩色多普勒速度标尺和专家标注可能不完整；本应用是医学教学辅助工具。")
            .put("recommended_next_data", "建议补充脱敏 DICOM cine loops、标准 12 体位、每个体位收缩态/舒张态配对、Doppler 速度标尺、Nyquist limit、测量截图和专家标签。")
            .toString()
    }

    private fun parseOrFallback(
        raw: String,
        processing: EdgeProcessingResult,
        patientMeta: PatientMeta,
        modelMode: String,
        study: StudyAnalysis?
    ): JSONObject {
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            JSONObject(heuristicGemma4StyleJson(processing, patientMeta, modelMode, study))
        }
    }

    private fun classifyTeachingCondition(study: StudyAnalysis): TeachingJudgment {
        val b = study.meanBMode
        val f = study.meanFlow
        val edgeDensity = b.getOrElse(5) { 0f }
        val entropy = b.getOrElse(6) { 0f }
        val chamberProxy = b.getOrElse(9) { 0f }
        val dopplerActive = f.getOrElse(4) { 0f }
        val turbulence = f.getOrElse(5) { 0f }
        val vorticity = f.getOrElse(8) { 0f }
        val contractility = study.contractilityProxy
        val views = study.frames.map { it.view }.toSet()
        val hasA4c = "A4C" in views
        val hasA5c = "A5C" in views
        val hasA2c = "A2C" in views
        val hasA3c = "A3C" in views
        val hasPlax = "PLAX" in views
        val hasPsaxAv = "PSAX-AV" in views
        val towards = f.getOrElse(0) { 0f }
        val away = f.getOrElse(1) { 0f }
        val signed = f.getOrElse(3) { 0.5f }
        val enoughPhase = study.systoleCount >= 1 && study.diastoleCount >= 1
        val broadCoverage = study.viewCount >= 6
        val lowEfCalibration = LowEfCalibration.estimate(study)
        val apicalLvView = hasA4c || hasA2c || hasA3c
        val calibratedLowEfSignal = enoughPhase && apicalLvView && lowEfCalibration.positive
        val motionLowEfSignal = enoughPhase &&
            study.contractilityFractionProxy < 0.30f &&
            chamberProxy > 0.025f

        val label: String
        val rationale: String
        when {
            dopplerActive > 0.14f && (turbulence > 0.055f || vorticity > 0.045f) && (hasPlax || hasA3c) -> {
                label = "中度二尖瓣反流"
                rationale = "PLAX/A3C 相关输入中 Doppler 活跃区和湍流/涡量代理明显升高，教学规则将其归入二尖瓣反流谱系。"
            }
            dopplerActive > 0.13f && hasA4c && (turbulence > 0.045f || vorticity > 0.04f) -> {
                label = "中度三尖瓣反流"
                rationale = "A4C 相关输入中 Doppler 活跃区较高并伴湍流/涡量代理升高，教学规则归入中度三尖瓣反流。"
            }
            dopplerActive > 0.07f && (hasPlax || hasA3c || hasA2c) && signed < 0.54f -> {
                label = "轻度二尖瓣反流"
                rationale = "二尖瓣相关切面中出现一定 Doppler 活跃区，方向代理偏向反流侧，但湍流代理未达到中度阈值。"
            }
            dopplerActive > 0.07f && hasA4c && signed >= 0.54f -> {
                label = "轻度三尖瓣反流"
                rationale = "A4C 输入中右心房室区常见反流教学模式与当前 Doppler 方向代理相符，活跃区未达到中重度阈值。"
            }
            dopplerActive > 0.09f && (hasA5c || hasPsaxAv) && (turbulence > 0.035f || vorticity > 0.035f) -> {
                label = "主动脉瓣轻度狭窄倾向"
                rationale = "A5C/主动脉瓣短轴相关输入中出现高速紊流代理，符合主动脉瓣口狭窄教学样例的早期阈值。"
            }
            dopplerActive > 0.08f && hasA5c && away > towards -> {
                label = "轻度主动脉瓣反流"
                rationale = "A5C 相关输入中 Doppler 方向代理偏离正常射流方向，教学规则将其归入主动脉瓣反流。"
            }
            dopplerActive > 0.11f && hasPsaxAv && (turbulence > 0.035f || vorticity > 0.035f) -> {
                label = "肺动脉瓣轻度反流"
                rationale = "主动脉瓣短轴层面附近的流场活跃和涡量代理升高，在当前简化规则中对应肺动脉瓣反流教学标签。"
            }
            calibratedLowEfSignal || motionLowEfSignal || (enoughPhase && contractility < 0.035f && chamberProxy > 0.035f) -> {
                label = "左心室收缩功能减低"
                rationale = "PC accuracy baseline: ${lowEfCalibration.compactText()}, contractility_fraction_proxy=${study.contractilityFractionProxy.format3()}, chamber_area_proxy=${chamberProxy.format3()}."
            }
            edgeDensity > 0.30f || entropy > 0.74f -> {
                label = "节段性室壁运动异常"
                rationale = "B-mode 差分矩阵边缘密度或纹理熵偏高，且未达到明确瓣膜反流阈值，教学规则归入室壁运动异常。"
            }
            dopplerActive > 0.045f -> {
                label = defaultMildValveLabel(views, signed, towards, away)
                rationale = "Doppler 活跃区存在但湍流代理不高，因此输出对应切面的轻度瓣膜反流教学标签。"
            }
            !enoughPhase -> {
                label = "图像证据不足，倾向未见明确异常"
                rationale = "缺少可靠的收缩/舒张配对，当前只能给出低置信度的教学参考判断。"
            }
            else -> {
                label = "未见明确心脏超声异常"
                rationale = "B-mode 结构代理、收缩舒张差异和 Doppler 代理未达到异常阈值。"
            }
        }
        val confidence = when {
            broadCoverage && enoughPhase -> "中等"
            enoughPhase -> "中低"
            else -> "低"
        }
        return TeachingJudgment(label, confidence, rationale)
    }

    private fun classifySinglePair(processing: EdgeProcessingResult): TeachingJudgment {
        val b = processing.bModeAnalysis.features
        val f = processing.dopplerAnalysis.features
        val label = when {
            f.getOrElse(4) { 0f } > 0.13f && f.getOrElse(5) { 0f } > 0.045f -> "中度三尖瓣反流"
            f.getOrElse(4) { 0f } > 0.07f -> "轻度二尖瓣反流"
            b.getOrElse(5) { 0f } > 0.30f || b.getOrElse(6) { 0f } > 0.74f -> "节段性室壁运动异常"
            else -> "图像证据不足，倾向未见明确异常"
        }
        return TeachingJudgment(label, "低", "手动单对图像缺少体位、相位和 DICOM 标尺信息，仅能给出低置信度教学标签。")
    }

    private fun defaultMildValveLabel(views: Set<String>, signed: Float, towards: Float, away: Float): String {
        return when {
            "A4C" in views && signed >= 0.52f -> "轻度三尖瓣反流"
            "PLAX" in views || "A3C" in views || "A2C" in views -> "轻度二尖瓣反流"
            "A5C" in views -> if (away > towards) "轻度主动脉瓣反流" else "主动脉瓣轻度狭窄倾向"
            "PSAX-AV" in views -> "肺动脉瓣轻度反流"
            else -> "轻度二尖瓣反流"
        }
    }

    private fun heuristicDiagnosis(study: StudyAnalysis): String {
        val judgment = classifyTeachingCondition(study)
        val b = study.meanBMode
        val f = study.meanFlow
        val lowEfCalibration = LowEfCalibration.estimate(study)
        val calibrationText = if (judgment.label == "左心室收缩功能减低") {
            " ${lowEfCalibration.compactText()}."
        } else {
            ""
        }
        val phasePhrase = buildString {
            append("系统自动识别出 ${study.diastoleCount} 个舒张态、${study.systoleCount} 个收缩态")
            if (study.systoleCount == 0 || study.diastoleCount == 0) append("，收缩/舒张配对不足")
        }
        val warning = if (study.coverageWarning.isBlank()) "" else " ${study.coverageWarning}"
        return "教学参考病症判断：${judgment.label}。本次输入包含 ${study.inputCount} 个文件/帧，覆盖约 ${study.viewCount} 个体位，$phasePhrase；" +
            "判断依据为：${judgment.rationale}B-mode 边缘密度 ${b[5].format3()}、纹理熵 ${b[6].format3()}、收缩舒张腔室面积代理差值 ${study.contractilityProxy.format3()}、contractility_fraction_proxy ${study.contractilityFractionProxy.format3()}；" +
            "Color Doppler 活跃区比例 ${f[4].format3()}、湍流代理 ${f[5].format3()}、涡量代理 ${f[8].format3()}。" +
            "综合当前体位覆盖、相位识别和边缘计算特征，本次教学参考置信度为${judgment.confidence}。$calibrationText$warning" +
            "该结论是为了医学教学和算法演示而给出的明确参考判断，不作为临床最终诊断、治疗建议或医嘱；正式判断仍需结合完整标准切面、DICOM 标尺、连续动态帧、病史、体征和超声医师报告。"
    }

    private fun Float.format3(): String = "%.3f".format(this)
}

private data class TeachingJudgment(
    val label: String,
    val confidence: String,
    val rationale: String
)
