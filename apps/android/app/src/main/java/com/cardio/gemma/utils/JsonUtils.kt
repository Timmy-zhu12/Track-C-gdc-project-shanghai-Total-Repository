package com.cardio.gemma.utils

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.cardio.gemma.data.DiagnosisResult

object JsonUtils {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun toJson(result: DiagnosisResult): String = gson.toJson(result)
    fun fromJson(json: String): DiagnosisResult = gson.fromJson(json, DiagnosisResult::class.java)
}
