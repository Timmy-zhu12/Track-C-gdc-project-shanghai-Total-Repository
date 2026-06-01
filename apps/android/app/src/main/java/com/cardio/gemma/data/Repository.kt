package com.cardio.gemma.data

import android.content.Context
import com.cardio.gemma.utils.JsonUtils
import java.io.File

object Repository {
    private const val REPORTS_DIR = "diagnosis_reports"

    fun saveResult(context: Context, result: DiagnosisResult): Boolean {
        return try {
            val reportsFolder = File(context.getExternalFilesDir(null), REPORTS_DIR).apply {
                if (!exists()) mkdirs()
            }
            val filename = "report_${result.timestamp}.json"
            val reportFile = File(reportsFolder, filename)
            reportFile.writeText(JsonUtils.toJson(result))
            true
        } catch (exception: Exception) {
            false
        }
    }
}
