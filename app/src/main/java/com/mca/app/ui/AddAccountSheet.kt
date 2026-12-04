package com.mca.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountSheet(
    suggestedLabel: String,
    onDismiss: () -> Unit,
    onCreateAndOpen: (String, String) -> Unit
) {
    var label by remember { mutableStateOf(suggestedLabel) }
    val s = LocalAppStrings.current
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(s.accounts.addAccount)
            OutlinedTextField(
                value = label,
                onValueChange = { label = it.take(40) },
                label = { Text(s.accounts.labelField) },
                modifier = Modifier.fillMaxWidth()
            )
            // v1.5.2: the create action is a primary action — aurora (§7).
            AuroraButton(
                text = s.accounts.createAndOpen,
                onClick = { onCreateAndOpen(label.trim().ifEmpty { suggestedLabel }, AccentPreset.TEAL.id) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
