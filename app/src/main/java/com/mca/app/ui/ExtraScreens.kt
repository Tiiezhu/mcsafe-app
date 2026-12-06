package com.mca.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
        // v1.5.3: back is an icon + text row, not a TextButton
        // with the "‹" text glyph (brief §3 purge).
        Row(
            modifier = Modifier.padding(top = 4.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onBack)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.ArrowBack,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                s.workspace.dashboard,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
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

/**
 * Help as a standalone screen (v1.5.2): three short answers built
 * from the app's own behavior — adding an account (including the
 * shared-profile trade-off on devices without multi-profile),
 * using Rooms (members must be opened + logged in first), and
 * sleeping accounts. Reached from the side menu.
 */
@Composable
fun HelpScreen() {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HelpEntry(title = s.misc.helpAddAccountTitle, body = s.misc.helpAddAccountBody)
        HelpEntry(title = s.misc.helpRoomsTitle, body = s.misc.helpRoomsBody)
        HelpEntry(title = s.misc.helpSleepTitle, body = s.misc.helpSleepBody)
    }
}

@Composable
private fun HelpEntry(title: String, body: String) {
    SolidCard(
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

/**
 * Jadwal Agentic ala Musang (v1.6.0): satu kartu per akun yang
 * punya tugas terjadwal — judul tugas saja, tidak pernah isi
 * prompt. Akun tanpa tugas tidak ditampilkan; bila tidak ada
 * satu pun, tampilkan empty state.
 */
@Composable
fun ScheduleScreen(accounts: List<MuseAccount>) {
    val s = LocalAppStrings.current
    val withTasks = accounts.filter { it.scheduledTasks.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (withTasks.isEmpty()) {
            Text(
                s.workspace.scheduleEmpty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }
        withTasks.forEach { account ->
            SolidCard(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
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
                    Text(
                        s.workspace.scheduleCount.replace("{n}", account.scheduledTasks.size.toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    account.scheduledTasks.forEach { title ->
                        Text(
                            "• $title",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}
