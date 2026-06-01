package com.cardio.gemma.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cardio.gemma.utils.FileUtils
import com.cardio.gemma.viewmodel.MainViewModel

@Composable
fun HomeScreen(navController: NavController, viewModel: MainViewModel) {
    val bmodeUri by viewModel.bmodeUri.collectAsState()
    val dopplerUri by viewModel.dopplerUri.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMsg by viewModel.errorMessage.collectAsState()
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let {
            viewModel.addImage(uri)
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("CardioGemma 心脏超声") }) },
        content = { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                item {
                    Button(onClick = { imagePickerLauncher.launch(arrayOf("image/*")) }) {
                        Text("选择 B-mode / Doppler 图像")
                    }
                }
                item {
                    ImagePreviewCard(title = "B-mode 图像", uri = bmodeUri, context = context)
                }
                item {
                    ImagePreviewCard(title = "Color Doppler 图像", uri = dopplerUri, context = context)
                }
                item {
                    Button(
                        onClick = {
                            viewModel.initGemma(context)
                            viewModel.analyze(context)
                            navController.navigate("diagnosis")
                        },
                        enabled = bmodeUri != null && dopplerUri != null && !isLoading
                    ) {
                        Text(if (isLoading) "分析中..." else "开始诊断")
                    }
                }
                if (errorMsg != null) {
                    item {
                        Text(text = errorMsg ?: "", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    )
}

@Composable
private fun ImagePreviewCard(title: String, uri: Uri?, context: Context) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp),
        elevation = CardDefaults.cardElevation(6.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (uri != null) {
                val bitmap = FileUtils.loadBitmapFromUri(context, uri)
                bitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = title,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Text(text = "请先选择 $title", style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
