package com.cardioconsult

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.compose.ui.platform.LocalContext
import com.cardioconsult.service.FileObserverService
import com.cardioconsult.ui.screen.FlowOverlayScreen
import com.cardioconsult.ui.screen.InputScreen
import com.cardioconsult.ui.screen.ResultScreen
import com.cardioconsult.ui.theme.CardioConsultTheme
import com.cardioconsult.viewmodel.DiagnosisViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun CardioApp() {
    val navController = rememberNavController()
    val viewModel: DiagnosisViewModel = viewModel()
    val context = LocalContext.current

    DisposableEffect(context, viewModel) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                val path = intent?.getStringExtra(FileObserverService.EXTRA_JSON_PATH) ?: return
                viewModel.importStudyFilePath(path)
            }
        }
        val filter = IntentFilter(FileObserverService.ACTION_STUDY_EXPORT_READY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose { context.unregisterReceiver(receiver) }
    }

    CardioConsultTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = "input") {
                composable("input") {
                    InputScreen(
                        viewModel = viewModel,
                        onNavigateToResult = {
                            navController.navigate("result")
                        }
                    )
                }
                composable("result") {
                    viewModel.uiState.collectAsState().value.report?.let { report ->
                        ResultScreen(
                            report = report,
                            onBack = { navController.popBackStack() },
                            onExport = { viewModel.exportReport(context) },
                            onViewOverlay = { navController.navigate("overlay") }
                        )
                    }
                }
                composable("overlay") {
                    FlowOverlayScreen(
                        overlayBitmap = viewModel.uiState.collectAsState().value.report?.flowOverlay,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
