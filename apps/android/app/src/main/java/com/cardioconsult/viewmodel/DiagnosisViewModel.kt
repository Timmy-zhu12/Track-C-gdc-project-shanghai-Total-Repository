package com.cardioconsult.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardioconsult.data.DiagnosisReport
import com.cardioconsult.data.PatientMeta
import com.cardioconsult.data.StudyExportImporter
import com.cardioconsult.processing.EdgeProcessingResult
import com.cardioconsult.processing.Gemma4Bridge
import com.cardioconsult.processing.GemmaInference
import com.cardioconsult.processing.ImagePreprocessor
import com.cardioconsult.processing.LoadedStudyImage
import com.cardioconsult.processing.StudyAnalysis
import com.cardioconsult.processing.StudyAnalyzer
import com.cardioconsult.processing.StudyInputLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

enum class DiagnosisStep {
    IDLE, IMPORTING, PREPROCESSING, DOPPLER_SOLVER, LLM_INFERENCE, COMPLETE, ERROR
}

data class DiagnosisUiState(
    val bModeBitmap: Bitmap? = null,
    val dopplerBitmap: Bitmap? = null,
    val patientMeta: PatientMeta = PatientMeta(),
    val canStartDiagnosis: Boolean = false,
    val step: DiagnosisStep = DiagnosisStep.IDLE,
    val progressMessage: String = "",
    val report: DiagnosisReport? = null,
    val errorMessage: String? = null,
    val processingResult: EdgeProcessingResult? = null,
    val modelStatus: String = "",
    val selectedImages: List<LoadedStudyImage> = emptyList(),
    val selectedInputSummary: String = "",
    val studyAnalysis: StudyAnalysis? = null
)

class DiagnosisViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(DiagnosisUiState())
    val uiState: StateFlow<DiagnosisUiState> = _uiState.asStateFlow()

    fun updatePatientMeta(meta: PatientMeta) {
        _uiState.value = _uiState.value.copy(patientMeta = meta)
    }

    fun onImageUriSelected(context: Context, type: ImageType, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val bitmap = loadBitmapFromUri(context, uri)
            if (bitmap != null) {
                val next = when (type) {
                    ImageType.B_MODE -> _uiState.value.copy(bModeBitmap = bitmap)
                    ImageType.DOPPLER -> _uiState.value.copy(dopplerBitmap = bitmap)
                }
                _uiState.value = next.copy(
                    canStartDiagnosis = next.bModeBitmap != null && next.dopplerBitmap != null,
                    errorMessage = null,
                    step = DiagnosisStep.IDLE,
                    selectedImages = emptyList(),
                    selectedInputSummary = "Manual pair mode: B-mode + Color Doppler.",
                    studyAnalysis = null
                )
            } else {
                _uiState.value = _uiState.value.copy(errorMessage = "Unable to load image from selected file.")
            }
        }
    }

    fun onStudyUrisSelected(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(
                step = DiagnosisStep.IMPORTING,
                progressMessage = "Loading image/DICOM/cine batch",
                report = null,
                errorMessage = null
            )
            val load = StudyInputLoader.loadUris(context, uris)
            if (load.images.isEmpty()) {
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.ERROR,
                    errorMessage = load.warnings.joinToString("\n").ifBlank { "No supported image/DICOM/cine files were loaded." }
                )
                return@launch
            }

            val study = StudyAnalyzer.analyze(load.images)
            val bPreview = study.frames.firstOrNull { !it.hasColorDoppler }?.loaded?.bitmap ?: load.images.first().bitmap
            val dPreview = study.frames.firstOrNull { it.hasColorDoppler }?.loaded?.bitmap ?: load.images.last().bitmap
            val warningText = if (load.warnings.isEmpty()) "" else "\nWarnings: ${load.warnings.joinToString("; ")}"
            _uiState.value = _uiState.value.copy(
                bModeBitmap = bPreview,
                dopplerBitmap = dPreview,
                patientMeta = mergePatientMeta(_uiState.value.patientMeta, load.patientMeta),
                canStartDiagnosis = true,
                step = DiagnosisStep.IDLE,
                progressMessage = "Loaded ${load.images.size} files/frames",
                errorMessage = null,
                selectedImages = load.images,
                selectedInputSummary = "${study.featureSummary}$warningText",
                studyAnalysis = study
            )
        }
    }

    fun refreshModelStatus(context: Context) {
        val status = Gemma4Bridge.status(context)
        _uiState.value = _uiState.value.copy(modelStatus = "${status.mode}: ${status.detail}")
    }

    fun loadLatestStudy(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(step = DiagnosisStep.IMPORTING, progressMessage = "Scanning ultrasound_export folders")
            val imported = StudyExportImporter.findLatestStudy(context)
            if (imported == null) {
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.ERROR,
                    errorMessage = "No valid ultrasound_export JSON or image pair found."
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    bModeBitmap = imported.bModeBitmap,
                    dopplerBitmap = imported.dopplerBitmap,
                    patientMeta = imported.patientMeta,
                    canStartDiagnosis = true,
                    step = DiagnosisStep.IDLE,
                    progressMessage = "Loaded ${imported.sourceFile?.name ?: imported.patientMeta.source}",
                    errorMessage = null,
                    selectedImages = imported.toLoadedImages(),
                    selectedInputSummary = "Loaded ultrasound_export image pair.",
                    studyAnalysis = null
                )
            }
        }
    }

    fun importStudyJson(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.value = _uiState.value.copy(step = DiagnosisStep.IMPORTING, progressMessage = "Parsing study JSON")
            val imported = StudyExportImporter.parseStudyUri(context, uri)
            if (imported == null) {
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.ERROR,
                    errorMessage = "Could not parse JSON. For SAF imports, use absolute image paths in b_mode and color_doppler."
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    bModeBitmap = imported.bModeBitmap,
                    dopplerBitmap = imported.dopplerBitmap,
                    patientMeta = imported.patientMeta,
                    canStartDiagnosis = true,
                    step = DiagnosisStep.IDLE,
                    progressMessage = "Study imported",
                    errorMessage = null,
                    selectedImages = imported.toLoadedImages(),
                    selectedInputSummary = "Imported JSON image pair.",
                    studyAnalysis = null
                )
            }
        }
    }

    fun importStudyFilePath(path: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val imported = runCatching { StudyExportImporter.parseStudyFile(File(path)) }.getOrNull()
            if (imported != null) {
                _uiState.value = _uiState.value.copy(
                    bModeBitmap = imported.bModeBitmap,
                    dopplerBitmap = imported.dopplerBitmap,
                    patientMeta = imported.patientMeta,
                    canStartDiagnosis = true,
                    step = DiagnosisStep.IDLE,
                    progressMessage = "Auto-loaded ${File(path).name}",
                    errorMessage = null,
                    selectedImages = imported.toLoadedImages(),
                    selectedInputSummary = "Auto-loaded ultrasound_export image pair.",
                    studyAnalysis = null
                )
            }
        }
    }

    fun loadLastExport(context: Context, type: ImageType) {
        val lastExport = File(context.getExternalFilesDir(null), "ultrasound_export")
        if (lastExport.exists() && lastExport.isDirectory) {
            val image = lastExport.listFiles { file -> file.extension.lowercase() in listOf("jpg", "jpeg", "png") }?.firstOrNull()
            image?.let {
                val bitmap = BitmapFactory.decodeFile(it.absolutePath)
                if (bitmap != null) {
                    val next = when (type) {
                        ImageType.B_MODE -> _uiState.value.copy(bModeBitmap = bitmap)
                        ImageType.DOPPLER -> _uiState.value.copy(dopplerBitmap = bitmap)
                    }
                    _uiState.value = next.copy(
                        canStartDiagnosis = next.bModeBitmap != null && next.dopplerBitmap != null,
                        selectedImages = emptyList(),
                        selectedInputSummary = "Manual pair mode: B-mode + Color Doppler.",
                        studyAnalysis = null
                    )
                }
            }
        }
    }

    fun startDiagnosis(context: Context) {
        if (!_uiState.value.canStartDiagnosis) return
        viewModelScope.launch(Dispatchers.Default) {
            try {
                val initial = _uiState.value
                val loadedImages = if (initial.selectedImages.isNotEmpty()) {
                    initial.selectedImages
                } else {
                    manualLoadedImages(initial.bModeBitmap, initial.dopplerBitmap)
                }
                if (loadedImages.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        step = DiagnosisStep.ERROR,
                        errorMessage = "No supported image frames are available for analysis."
                    )
                    return@launch
                }
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.PREPROCESSING,
                    progressMessage = "Running B-mode DoG, phase detection, and 12-view aggregation",
                    report = null,
                    processingResult = null,
                    errorMessage = null
                )
                val study = initial.studyAnalysis ?: StudyAnalyzer.analyze(loadedImages)
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.DOPPLER_SOLVER,
                    progressMessage = "Converting Color Doppler HSV to vector fields across ${study.inputCount} files/frames"
                )
                val processing = StudyAnalyzer.toEdgeProcessingResult(study)
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.LLM_INFERENCE,
                    progressMessage = "Running Gemma4 4B MediaPipe / LiteRT on-device inference with precise teaching-label fallback",
                    processingResult = processing,
                    studyAnalysis = study,
                    selectedInputSummary = study.featureSummary
                )
                val report = GemmaInference.runInference(context, processing, _uiState.value.patientMeta, study)
                _uiState.value = _uiState.value.copy(
                    step = DiagnosisStep.COMPLETE,
                    report = report,
                    processingResult = processing,
                    progressMessage = "Research report complete"
                )
            } catch (error: Exception) {
                _uiState.value = _uiState.value.copy(step = DiagnosisStep.ERROR, errorMessage = error.message ?: "Unknown error")
            }
        }
    }

    fun exportReport(context: Context) {
        val report = _uiState.value.report ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val exportFolder = File(context.getExternalFilesDir(null), "ultrasound_export/diagnosis")
            if (!exportFolder.exists()) exportFolder.mkdirs()
            val outputFile = File(exportFolder, "cardio_consult_report_${System.currentTimeMillis()}.json")
            outputFile.writeText(report.toJson())
        }
    }

    private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
    }

    private fun manualLoadedImages(bMode: Bitmap?, doppler: Bitmap?): List<LoadedStudyImage> {
        val images = mutableListOf<LoadedStudyImage>()
        if (bMode != null) {
            images += LoadedStudyImage(
                displayName = "manual_b_mode.png",
                frameIndex = 0,
                bitmap = bMode,
                sourceType = "manual"
            )
        }
        if (doppler != null) {
            images += LoadedStudyImage(
                displayName = "manual_color_doppler.png",
                frameIndex = 0,
                bitmap = doppler,
                sourceType = "manual"
            )
        }
        return images
    }

    private fun mergePatientMeta(current: PatientMeta, imported: PatientMeta?): PatientMeta {
        if (imported == null) return current
        return PatientMeta(
            patientId = current.patientId.ifBlank { imported.patientId },
            date = current.date.ifBlank { imported.date },
            source = if (current.source == "manual" || current.source.isBlank()) imported.source else current.source,
            studyId = current.studyId.ifBlank { imported.studyId },
            notes = current.notes.ifBlank { imported.notes }
        )
    }

    private fun com.cardioconsult.data.ImportedStudy.toLoadedImages(): List<LoadedStudyImage> {
        val sourceName = sourceFile?.nameWithoutExtension ?: patientMeta.source.ifBlank { "ultrasound_export" }
        return listOf(
            LoadedStudyImage("${sourceName}_b_mode.png", 0, bModeBitmap, "ultrasound_export"),
            LoadedStudyImage("${sourceName}_color_doppler.png", 0, dopplerBitmap, "ultrasound_export")
        )
    }
}

enum class ImageType {
    B_MODE, DOPPLER
}
