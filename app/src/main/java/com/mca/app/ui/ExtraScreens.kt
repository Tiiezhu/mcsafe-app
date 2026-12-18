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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Format tanggal "dd MMM, HH:mm" sesuai lokal perangkat. */
internal fun formatLastOpened(epochMs: Long): String {
    if (epochMs <= 0L) return "-"
    return SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(epochMs))
}

/**
 * Kerangka layar sekunder (v1.7.0): tombol kembali neumorphic + judul
 * di sampingnya, lalu konten bergulir. Padding horizontal ditaruh di
 * dalam scroll agar bayangan timbul kartu di tepi tidak terpotong.
 */
@Composable
fun SubScreenScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val s = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeoIconButton(
                icon = NeoIcons.Back,
                contentDescription = s.workspace.dashboard,
                onClick = onBack
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(14.dp))
        content()
        Spacer(Modifier.height(24.dp))
    }
}

/** Layar Aktivitas: grafik 7 hari dan total pembukaan akun. */
@Composable
fun ActivityScreen(dailyActivity: List<DailyActivityPoint>) {
    val s = LocalAppStrings.current
    val total = dailyActivity.sumOf { it.count }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SolidCard(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                ActivityChart(points = dailyActivity)
            }
        }
        SolidCard(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.nav.activityOpens,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = total.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Layar Bantuan: tiga panduan singkat perilaku aplikasi. */
@Composable
fun HelpScreen() {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        HelpEntry(title = s.misc.helpAddAccountTitle, body = s.misc.helpAddAccountBody)
        HelpEntry(title = s.misc.helpRoomsTitle, body = s.misc.helpRoomsBody)
        HelpEntry(title = s.misc.helpSleepTitle, body = s.misc.helpSleepBody)
    }
}

@Composable
private fun HelpEntry(title: String, body: String) {
    SolidCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                fontSize = 15.sp,
                fontWeight = FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Layar Statistik: satu kartu neumorphic per akun. */
@Composable
fun StatsScreen(
    accounts: List<MuseAccount>,
    accountStats: Map<String, AccountStats>
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (accounts.isEmpty()) {
            Text(
                text = s.accounts.noAccounts,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        accounts.forEach { account ->
            val stats = accountStats[account.id]
            val used = account.usageQuota?.weeklyUsedPercent
                ?: account.usageQuota?.additionalUsedPercent
            SolidCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = account.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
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
 * Jadwal Agentic: satu kartu neumorphic per akun yang punya tugas
 * terjadwal — hanya judul tugas, tidak pernah isi chat/prompt.
 */
@Composable
fun ScheduleScreen(accounts: List<MuseAccount>) {
    val s = LocalAppStrings.current
    val withTasks = accounts.filter { it.scheduledTasks.isNotEmpty() }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (withTasks.isEmpty()) {
            Text(
                text = s.workspace.scheduleEmpty,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }
        withTasks.forEach { account ->
            SolidCard(
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = account.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = s.workspace.scheduleCount.replace(
                            "{n}",
                            account.scheduledTasks.size.toString()
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    account.scheduledTasks.forEach { title ->
                        Text(
                            text = "• $title",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
