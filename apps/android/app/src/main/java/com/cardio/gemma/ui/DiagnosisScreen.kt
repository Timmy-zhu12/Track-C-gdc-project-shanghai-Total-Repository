package com.cardio.gemma.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.cardio.gemma.data.DiagnosisResult
import com.cardio.gemma.data.Repository
import com.cardio.gemma.viewmodel.MainViewModel
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet

@Composable
fun DiagnosisScreen(navController: NavController, viewModel: MainViewModel) {
    val result by viewModel.diagnosisResult.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("诊断结果") })
        },
        content = { padding ->
            Column(modifier = Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                result?.let {
                    DiagnosisResultCard(it)
                    FeatureChart(title = "B-mode 特征", values = it.bmodeFeatures)
                    FeatureChart(title = "Flow 特征", values = it.flowFeatures)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = { navController.popBackStack() }, modifier = Modifier.weight(1f)) {
                            Text("返回")
                        }
                        Button(onClick = {
                            if (Repository.saveResult(context, it)) {
                                Toast.makeText(context, "已保存诊断报告", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "保存失败", Toast.LENGTH_SHORT).show()
                            }
                        }, modifier = Modifier.weight(1f)) {
                            Text("保存报告")
                        }
                    }
                } ?: run {
                    Text("未获取诊断结果", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    )
}

@Composable
fun DiagnosisResultCard(result: DiagnosisResult) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("模型诊断", style = MaterialTheme.typography.titleLarge)
            Text("${result.diagnosisText}", style = MaterialTheme.typography.bodyMedium)
            Text("结果时间：${result.timestamp}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun FeatureChart(title: String, values: List<Float>) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            AndroidView(factory = { context ->
                LineChart(context).apply {
                    legend.isEnabled = true
                    legend.textSize = 12f
                    description.isEnabled = false
                    setTouchEnabled(false)
                }
            }, update = { chart ->
                val entries = values.mapIndexed { index, value -> Entry(index.toFloat(), value) }
                val dataSet = LineDataSet(entries, title).apply {
                    color = MaterialTheme.colorScheme.primary.toArgb()
                    setDrawCircles(true)
                    lineWidth = 2f
                    circleRadius = 4f
                    setDrawValues(false)
                }
                chart.data = LineData(dataSet)
                chart.invalidate()
            })
        }
    }
}
