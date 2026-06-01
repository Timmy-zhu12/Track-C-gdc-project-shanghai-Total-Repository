package com.cardioconsult.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Environment
import org.json.JSONObject
import java.io.File

data class ImportedStudy(
    val patientMeta: PatientMeta,
    val bModeBitmap: Bitmap,
    val dopplerBitmap: Bitmap,
    val sourceFile: File?
)

object StudyExportImporter {
    private val imageExtensions = setOf("png", "jpg", "jpeg")

    fun findLatestStudy(context: Context): ImportedStudy? {
        val candidates = exportDirectories(context)
            .filter { it.exists() && it.isDirectory }
            .flatMap { dir -> dir.listFiles { file -> file.extension.lowercase() == "json" }?.toList().orEmpty() }
            .sortedByDescending { it.lastModified() }

        for (jsonFile in candidates) {
            parseStudyFile(jsonFile)?.let { return it }
        }
        return loadLooseImages(context)
    }

    fun parseStudyUri(context: Context, uri: Uri): ImportedStudy? {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: return null
        return parseStudyJson(JSONObject(text), baseDir = null, sourceFile = null)
    }

    fun parseStudyFile(jsonFile: File): ImportedStudy? {
        val json = JSONObject(jsonFile.readText())
        return parseStudyJson(json, jsonFile.parentFile, jsonFile)
    }

    private fun parseStudyJson(json: JSONObject, baseDir: File?, sourceFile: File?): ImportedStudy? {
        val bModePath = json.optString("b_mode", json.optString("bMode", json.optString("bmode")))
        val dopplerPath = json.optString("color_doppler", json.optString("doppler", json.optString("colorDoppler")))
        val bMode = decodeReferencedBitmap(bModePath, baseDir) ?: return null
        val doppler = decodeReferencedBitmap(dopplerPath, baseDir) ?: return null
        val meta = PatientMeta(
            patientId = json.optString("patient_id", json.optString("patientId", "ANON")),
            studyId = json.optString("study_id", json.optString("studyId", sourceFile?.nameWithoutExtension.orEmpty())),
            date = json.optString("study_date", json.optString("examDate", json.optString("date"))),
            source = json.optString("source", "ultrasound_export"),
            notes = json.optJSONObject("params")?.toString().orEmpty()
        )
        return ImportedStudy(meta, bMode, doppler, sourceFile)
    }

    private fun decodeReferencedBitmap(path: String, baseDir: File?): Bitmap? {
        if (path.isBlank()) return null
        val direct = File(path)
        val file = when {
            direct.isAbsolute -> direct
            baseDir != null -> File(baseDir, path)
            else -> direct
        }
        return if (file.exists() && file.extension.lowercase() in imageExtensions) {
            BitmapFactory.decodeFile(file.absolutePath)
        } else {
            null
        }
    }

    private fun loadLooseImages(context: Context): ImportedStudy? {
        for (dir in exportDirectories(context)) {
            val images = dir.listFiles { file -> file.extension.lowercase() in imageExtensions }
                ?.sortedByDescending { it.lastModified() }
                .orEmpty()
            if (images.size >= 2) {
                val bModeFile = images.firstOrNull { it.name.contains("b", ignoreCase = true) || it.name.contains("mode", ignoreCase = true) }
                    ?: images[1]
                val dopplerFile = images.firstOrNull { it.name.contains("doppler", ignoreCase = true) || it.name.contains("color", ignoreCase = true) }
                    ?: images[0]
                val bMode = BitmapFactory.decodeFile(bModeFile.absolutePath)
                val doppler = BitmapFactory.decodeFile(dopplerFile.absolutePath)
                if (bMode != null && doppler != null) {
                    return ImportedStudy(
                        patientMeta = PatientMeta(
                            patientId = "ANON",
                            studyId = dir.name,
                            date = "",
                            source = "loose_images:${dir.absolutePath}"
                        ),
                        bModeBitmap = bMode,
                        dopplerBitmap = doppler,
                        sourceFile = null
                    )
                }
            }
        }
        return null
    }

    fun exportDirectories(context: Context): List<File> {
        val appDir = File(context.getExternalFilesDir(null), "ultrasound_export")
        val publicDir = File(Environment.getExternalStorageDirectory(), "ultrasound_export")
        return listOf(appDir, publicDir)
    }
}
