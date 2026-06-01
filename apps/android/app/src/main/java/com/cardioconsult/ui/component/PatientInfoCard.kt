package com.cardioconsult.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cardioconsult.data.PatientMeta

@Composable
fun PatientInfoCard(meta: PatientMeta, onMetaChange: (PatientMeta) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = "Patient Information", style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = meta.patientId,
                onValueChange = { onMetaChange(meta.copy(patientId = it)) },
                label = { Text("De-identified patient ID") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = meta.studyId,
                onValueChange = { onMetaChange(meta.copy(studyId = it)) },
                label = { Text("Study ID") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = meta.date,
                onValueChange = { onMetaChange(meta.copy(date = it)) },
                label = { Text("Exam Date") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Source: ${meta.source}", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            }
            OutlinedTextField(
                value = meta.notes,
                onValueChange = { onMetaChange(meta.copy(notes = it)) },
                label = { Text("Notes / acquisition metadata") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
