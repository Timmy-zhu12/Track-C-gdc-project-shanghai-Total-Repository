package com.cardioconsult.ui.screen

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlowOverlayScreen(overlayBitmap: Bitmap?, onBack: () -> Unit) {
    val scale = remember { mutableFloatStateOf(1f) }
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Flow Overlay") }, navigationIcon = {
                IconButton(onClick = onBack) {
                    Text("Back", color = MaterialTheme.colorScheme.onPrimary)
                }
            })
        }
    ) { padding ->
        Box(modifier = Modifier
            .padding(padding)
            .fillMaxSize(), contentAlignment = Alignment.Center) {
            if (overlayBitmap != null) {
                Image(
                    bitmap = overlayBitmap.asImageBitmap(),
                    contentDescription = "Flow overlay",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = scale.value, scaleY = scale.value)
                        .pointerInput(Unit) {
                            detectTransformGestures { _, _, zoom, _ ->
                                scale.value = (scale.value * zoom).coerceIn(1f, 4f)
                            }
                        }
                )
            } else {
                Text("No overlay available", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
