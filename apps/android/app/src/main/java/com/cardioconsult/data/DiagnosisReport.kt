package com.cardioconsult.data

import android.graphics.Bitmap
import org.json.JSONObject

data class DiagnosisReport(
    val patientMeta: PatientMeta,
    val teachingDiagnosis: String = "",
    val teachingConfidence: String = "",
    val echoOpinion: String,
    val intervOpinion: String,
    val surgeonOpinion: String,
    val consensus: String,
    val flowOverlay: Bitmap? = null,
    val featureSummary: String = "",
    val limitations: String = "",
    val recommendedNextData: String = "",
    val modelMode: String = "Local rule fallback",
    val featureVersion: String = "edge-v2",
    val bModeFeatures: List<Float> = emptyList(),
    val flowFeatures: List<Float> = emptyList(),
    val inputCount: Int = 0,
    val viewCount: Int = 0,
    val systoleCount: Int = 0,
    val diastoleCount: Int = 0,
    val contractilityProxy: Float = 0f,
    val contractilityFractionProxy: Float = 0f,
    val timestamp: Long = System.currentTimeMillis(),
    val disclaimer: String = "医学教学辅助原型。仅供参考，不作为临床最终诊断、治疗建议或医嘱。"
) {
    fun toJson(): String {
        val json = JSONObject()
        json.put("patientId", patientMeta.patientId)
        json.put("studyId", patientMeta.studyId)
        json.put("examDate", patientMeta.date)
        json.put("source", patientMeta.source)
        json.put("notes", patientMeta.notes)
        json.put("teachingDiagnosis", teachingDiagnosis)
        json.put("teachingConfidence", teachingConfidence)
        json.put("echoOpinion", echoOpinion)
        json.put("intervOpinion", intervOpinion)
        json.put("surgeonOpinion", surgeonOpinion)
        json.put("consensus", consensus)
        json.put("featureSummary", featureSummary)
        json.put("limitations", limitations)
        json.put("recommendedNextData", recommendedNextData)
        json.put("modelMode", modelMode)
        json.put("featureVersion", featureVersion)
        json.put("timestamp", timestamp)
        json.put("disclaimer", disclaimer)
        json.put("inputCount", inputCount)
        json.put("viewCount", viewCount)
        json.put("systoleCount", systoleCount)
        json.put("diastoleCount", diastoleCount)
        json.put("contractilityProxy", contractilityProxy)
        json.put("contractilityFractionProxy", contractilityFractionProxy)
        json.put("bModeFeatures", bModeFeatures)
        json.put("flowFeatures", flowFeatures)
        return json.toString(2)
    }
}
