package com.cardioconsult.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cardioconsult.data.DiagnosisReport
import com.cardioconsult.ui.component.ExpertOpinionTab
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    report: DiagnosisReport,
    onBack: () -> Unit,
    onExport: () -> Unit,
    onViewOverlay: () -> Unit
) {
    var selectedTab = remember { mutableIntStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diagnosis Report") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Text(
                    text = report.disclaimer,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("教学参考病症判断", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = report.teachingDiagnosis.ifBlank { "图像证据不足，倾向未见明确异常" },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "置信度：${report.teachingConfidence.ifBlank { "低" }} · 输入 ${report.inputCount} 文件/帧 · ${report.viewCount} 体位 · 舒张 ${report.diastoleCount} / 收缩 ${report.systoleCount}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            TabRow(selectedTabIndex = selectedTab.value) {
                Tab(selected = selectedTab.value == 0, onClick = { selectedTab.value = 0 }, text = { Text("Echo") })
                Tab(selected = selectedTab.value == 1, onClick = { selectedTab.value = 1 }, text = { Text("Interv") })
                Tab(selected = selectedTab.value == 2, onClick = { selectedTab.value = 2 }, text = { Text("Surg") })
            }
            when (selectedTab.value) {
                0 -> ExpertOpinionTab("Echocardiographer", report.echoOpinion)
                1 -> ExpertOpinionTab("Interventional Cardiologist", report.intervOpinion)
                2 -> ExpertOpinionTab("Cardiac Surgeon", report.surgeonOpinion)
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Text(
                    text = "Consensus: ${report.consensus}",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Edge computing summary", style = MaterialTheme.typography.titleMedium)
                    Text(report.featureSummary, style = MaterialTheme.typography.bodySmall)
                    Text("Model mode: ${report.modelMode}", style = MaterialTheme.typography.bodySmall)
                    Text("Feature version: ${report.featureVersion}", style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Limitations", style = MaterialTheme.typography.titleMedium)
                    Text(report.limitations, style = MaterialTheme.typography.bodySmall)
                    Text("Recommended next data", style = MaterialTheme.typography.titleMedium)
                    Text(report.recommendedNextData, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onViewOverlay, modifier = Modifier.weight(1f)) {
                    Text("View Flow Overlay")
                }
                Button(onClick = onExport, modifier = Modifier.weight(1f)) {
                    Text("Export Report")
                }
            }
        }
    }
}
