package com.mca.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Seksi Performa (v1.7.0): Bersihkan Cache, Tidurkan Semua Akun, dan
 * tombol utama Peningkatan Memori. Semua callback tetap di MainActivity.
 */
@Composable
fun PerformanceSection(
    onClearCache: () -> Unit,
    onMemoryBoost: () -> Unit,
    onSleepAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Column(modifier = modifier) {
        SectionTitle(s.settings.performance)
        SettingsCard {
            PerformanceRow(s.settings.clearCache, onClearCache)
            PerformanceRow(s.accounts.sleepAll, onSleepAll)
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(
            text = s.settings.memoryBoost,
            onClick = onMemoryBoost,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PerformanceRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
