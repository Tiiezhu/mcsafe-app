package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Sheet tambah slot akun baru bergaya neumorphism (v1.7.0). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddAccountSheet(
    suggestedLabel: String,
    onDismiss: () -> Unit,
    onCreateAndOpen: (String, String) -> Unit
) {
    var label by remember { mutableStateOf(suggestedLabel) }
    val s = LocalAppStrings.current
    val neo = LocalNeo.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 44.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(neo.shadowDark)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = s.accounts.addAccount,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            NeoTextField(
                value = label,
                onValueChange = { label = it.take(40) },
                placeholder = s.accounts.labelField,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            PrimaryButton(
                text = s.accounts.createAndOpen,
                onClick = {
                    onCreateAndOpen(
                        label.trim().ifEmpty { suggestedLabel },
                        AccentPreset.TEAL.id
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            )
        }
    }
}
