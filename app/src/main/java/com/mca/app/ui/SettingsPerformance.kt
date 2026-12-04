package com.mca.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * v1.5.0 — "Performa" section: Bersihkan Cache, Peningkatan
 * Memori, Tidurkan Semua Akun. Since v1.5.2 it lives on Home
 * (Settings keeps the same section — the brief allows both).
 *
 * This file only draws the rows. The wiring (what each callback
 * does) lives in MainActivity:
 *   onClearCache  -> SafeWebViewManager.clearCache()
 *                    + toast s.settings.toastCacheCleared
 *   onMemoryBoost -> clearCache() + sleepAllAccounts()
 *                    + toast s.settings.toastMemoryBoosted
 *   onSleepAll    -> sleepAllAccounts() + toast s.accounts.toastSlept
 *
 * v1.5.2: glass card + the main action (Memory Boost) as a full
 * width aurora button (§7); the other two stay plain glass rows.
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
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column {
                PerformanceRow(s.settings.clearCache, onClearCache)
                PerformanceRow(s.accounts.sleepAll, onSleepAll)
            }
        }
        Spacer(Modifier.height(8.dp))
        AuroraButton(
            text = s.settings.memoryBoost,
            onClick = onMemoryBoost,
            modifier = Modifier.fillMaxWidth()
        )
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
