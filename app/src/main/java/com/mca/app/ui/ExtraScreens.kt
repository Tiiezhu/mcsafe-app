package com.mca.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** "dd MMM, HH:mm" in the device locale — no hardcoded language. */
internal fun formatLastOpened(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(epochMs))
}

/**
 * Scaffold for the standalone screens (v1.5.0): back to Dashboard
 * + title, scrollable content below.
 */
@Composable
fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val s = LocalAppStrings.current
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.padding(top = 4.dp)
        ) {
            Text("‹ ${s.workspace.dashboard}", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        content()
        Spacer(Modifier.height(8.dp))
    }
}

/** Activity as a standalone screen (v1.5.0): 7-day chart + total opens. */
@Composable
fun ActivityScreen(dailyActivity: List<DailyActivityPoint>) {
    val s = LocalAppStrings.current
    val total = dailyActivity.sumOf { it.count }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                ActivityChart(points = dailyActivity)
            }
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(s.nav.activityOpens, style = MaterialTheme.typography.bodyLarge)
                Text(
                    total.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/** Statistics as a standalone screen (v1.5.0): one card per account. */
@Composable
fun StatsScreen(
    accounts: List<MuseAccount>,
    accountStats: Map<String, AccountStats>
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (accounts.isEmpty()) {
            Text(
                s.accounts.noAccounts,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        accounts.forEach { account ->
            val stats = accountStats[account.id]
            val used = account.usageQuota?.weeklyUsedPercent
                ?: account.usageQuota?.additionalUsedPercent
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        account.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    InfoRow(s.settings.statsOpens, stats?.opens?.toString() ?: "0")
                    InfoRow(
                        s.settings.statsLastOpened,
                        stats?.takeIf { it.lastOpenedAt > 0L }?.let {
                            formatLastOpened(it.lastOpenedAt)
                        } ?: "-"
                    )
                    InfoRow(s.settings.statsQuotaUsed, used?.let { "$it%" } ?: "-")
                }
            }
        }
    }
}
