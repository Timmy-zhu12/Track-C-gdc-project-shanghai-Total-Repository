package com.cardio.gemma.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cardio.gemma.data.DiagnosisResult
import com.cardio.gemma.ml.GemmaInference
import com.cardio.gemma.processor.BModeProcessor
import com.cardio.gemma.processor.ColorDopplerProcessor
import com.cardio.gemma.processor.FeatureNormalizer
import com.cardio.gemma.utils.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel : ViewModel() {
    private val _bmodeUri = MutableStateFlow<Uri?>(null)
    val bmodeUri: StateFlow<Uri?> = _bmodeUri

    private val _dopplerUri = MutableStateFlow<Uri?>(null)
    val dopplerUri: StateFlow<Uri?> = _dopplerUri

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val _diagnosisResult = MutableStateFlow<DiagnosisResult?>(null)
    val diagnosisResult: StateFlow<DiagnosisResult?> = _diagnosisResult

    private val bmodeProcessor = BModeProcessor()
    private val dopplerProcessor = ColorDopplerProcessor()
    private lateinit var gemmaInference: GemmaInference

    fun initGemma(context: Context, assetPath: String = "models/gemma4-E4B-it.task") {
        val modelFile = context.filesDir.resolve("gemma4.task")
        if (!modelFile.exists()) {
            FileUtils.copyAssetToFile(context, assetPath, modelFile.absolutePath)
        }
        gemmaInference = GemmaInference(modelFile.absolutePath)
    }

    fun addImage(uri: Uri) {
        if (_bmodeUri.value == null) {
            _bmodeUri.value = uri
        } else {
            _dopplerUri.value = uri
        }
        _errorMessage.value = null
    }

    fun analyze(context: Context) {
        if (_bmodeUri.value == null || _dopplerUri.value == null) {
            _errorMessage.value = "请先选择 B-mode 和 Doppler 图像。"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val bmodeBitmap = FileUtils.loadBitmapFromUri(context, _bmodeUri.value!!)
                    ?: throw IllegalStateException("无法加载 B-mode 图像")
                val dopplerBitmap = FileUtils.loadBitmapFromUri(context, _dopplerUri.value!!)
                    ?: throw IllegalStateException("无法加载 Doppler 图像")

                val bmodeFeatures = withContext(Dispatchers.Default) {
                    bmodeProcessor.extractFeatures(bmodeBitmap)
                }
                val normalizedBmode = FeatureNormalizer.normalizeBmode(bmodeFeatures)

                val flowFeatures = withContext(Dispatchers.Default) {
                    dopplerProcessor.computeFeatures(dopplerBitmap)
                }
                val normalizedFlow = FeatureNormalizer.normalizeFlow(flowFeatures)

                val prompt = buildPrompt(normalizedBmode, normalizedFlow)
                val diagnosisText = gemmaInference.generate(prompt)

                _diagnosisResult.value = DiagnosisResult(
                    bmodeFeatures = bmodeFeatures.toList(),
                    flowFeatures = flowFeatures.toList(),
                    diagnosisText = diagnosisText,
                    timestamp = System.currentTimeMillis()
                )
            } catch (exception: Exception) {
                _errorMessage.value = exception.message ?: "诊断失败"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun buildPrompt(bmode: FloatArray, flow: FloatArray): String {
        val featureBlock = buildString {
            append("B-mode 特征:\n")
            bmode.forEachIndexed { index, value -> append("f${index + 1}=${"%.5f".format(value)} ") }
            append("\nColor Doppler 特征:\n")
            flow.forEachIndexed { index, value -> append("g${index + 1}=${"%.5f".format(value)} ") }
        }
        return """
            |You are a panel of three cardiac experts. Use the following extracted ultrasound metrics to produce a JSON diagnosis.
            |$featureBlock
            |Respond ONLY with a JSON object containing keys: echo_opinion, interv_opinion, surgeon_opinion, consensus.
        """.trimMargin()
    }
}
