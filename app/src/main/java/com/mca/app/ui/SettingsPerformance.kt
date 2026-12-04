package com.mca.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * v1.5.0 — "Performa" section for Settings: Bersihkan Cache,
 * Peningkatan Memori, Tidurkan Semua Akun.
 *
 * This file only draws the rows. The wiring (what each callback
 * does) lives with the merger agent in SettingsScreen/MainActivity:
 *   onClearCache  -> SafeWebViewManager.clearCache()
 *                    + toast s.settings.toastCacheCleared
 *   onMemoryBoost -> clearCache() + sleepAllAccounts()
 *                    + toast s.settings.toastMemoryBoosted
 *   onSleepAll    -> sleepAllAccounts() + toast s.accounts.toastSlept
 *
 * Row/title helpers are local copies of the ones in SettingsScreen.kt
 * (those are private to that file, so they cannot be reused here).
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
        Text(
            text = s.settings.performance,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column {
                PerformanceRow(s.settings.clearCache, onClearCache)
                PerformanceRow(s.settings.memoryBoost, onMemoryBoost)
                PerformanceRow(s.accounts.sleepAll, onSleepAll)
            }
        }
    }
}

@Composable
private fun PerformanceRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
