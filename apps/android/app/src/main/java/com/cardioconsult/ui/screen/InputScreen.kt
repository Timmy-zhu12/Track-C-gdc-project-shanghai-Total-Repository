package com.cardioconsult.ui.screen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.cardioconsult.data.PatientMeta
import com.cardioconsult.ui.component.DiagnosticProgress
import com.cardioconsult.ui.component.ImagePickerCard
import com.cardioconsult.ui.component.PatientInfoCard
import com.cardioconsult.viewmodel.DiagnosisStep
import com.cardioconsult.viewmodel.DiagnosisViewModel
import com.cardioconsult.viewmodel.ImageType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InputScreen(
    viewModel: DiagnosisViewModel,
    onNavigateToResult: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var selectedType by remember { mutableStateOf<ImageType?>(null) }
    var showSheet by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { viewModel.onImageUriSelected(context, selectedType ?: ImageType.B_MODE, it) }
    }
    val batchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        viewModel.onStudyUrisSelected(context, uris)
    }
    val studyJsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri?.let { viewModel.importStudyJson(context, it) }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshModelStatus(context)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("CardioConsult Edge") }) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                ImagePickerCard(
                    title = "B-mode",
                    bitmap = uiState.bModeBitmap,
                    onClick = {
                        selectedType = ImageType.B_MODE
                        showSheet = true
                    },
                    modifier = Modifier.weight(1f)
                )
                ImagePickerCard(
                    title = "Color Doppler",
                    bitmap = uiState.dopplerBitmap,
                    onClick = {
                        selectedType = ImageType.DOPPLER
                        showSheet = true
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            Button(
                onClick = { batchPicker.launch(arrayOf("image/*", "video/*", "application/dicom", "application/octet-stream")) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Import Image / DICOM / Cine Batch")
            }
            if (uiState.selectedInputSummary.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Selected study input", style = MaterialTheme.typography.titleSmall)
                        Text(uiState.selectedInputSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            PatientInfoCard(meta = uiState.patientMeta, onMetaChange = viewModel::updatePatientMeta)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Gemma4 4B MediaPipe / LiteRT mode", style = MaterialTheme.typography.titleMedium)
                    Text(uiState.modelStatus.ifBlank { "Checking MediaPipe Tasks model files..." }, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { viewModel.loadLatestStudy(context) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Load ultrasound_export")
                }
                Button(
                    onClick = { studyJsonPicker.launch(arrayOf("application/json", "text/*", "application/octet-stream")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Import JSON")
                }
            }
            Button(
                onClick = { viewModel.startDiagnosis(context) },
                modifier = Modifier.fillMaxWidth(),
                enabled = uiState.canStartDiagnosis && uiState.step == DiagnosisStep.IDLE
            ) {
                Text("Start Multi-Expert Diagnosis")
            }
            if (uiState.step != DiagnosisStep.IDLE) {
                DiagnosticProgress(step = uiState.step.name, message = uiState.progressMessage)
            }
            uiState.errorMessage?.let {
                Text(text = it, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showSheet) {
        BottomSheet(
            onDismiss = { showSheet = false },
            onChoose = { source ->
                showSheet = false
                when (source) {
                    "Last export" -> viewModel.loadLastExport(context, selectedType ?: ImageType.B_MODE)
                    "Gallery" -> imagePicker.launch(arrayOf("image/*", "video/*", "application/dicom", "application/octet-stream"))
                    "File manager" -> imagePicker.launch(arrayOf("image/*", "video/*", "application/dicom", "application/octet-stream"))
                }
            }
        )
    }

    LaunchedEffect(uiState.step) {
        if (uiState.step == DiagnosisStep.COMPLETE) {
            onNavigateToResult()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BottomSheet(onDismiss: () -> Unit, onChoose: (String) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose image source", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            Button(onClick = { onChoose("Last export") }, modifier = Modifier.fillMaxWidth()) {
                Text("Load from last export")
            }
            Button(onClick = { onChoose("Gallery") }, modifier = Modifier.fillMaxWidth()) {
                Text("Gallery")
            }
            Button(onClick = { onChoose("File manager") }, modifier = Modifier.fillMaxWidth()) {
                Text("File manager")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
