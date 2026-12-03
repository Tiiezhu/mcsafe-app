package com.museai.safecontainer.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.museai.safecontainer.BuildConfig
import com.museai.safecontainer.R

@Composable
fun AccountSwitcherScreen(
    accounts: List<MuseAccount>,
    selectedHomeTab: HomeTab,
    selectedFilter: AccountFilter,
    telemetry: HomeTelemetry,
    dailyActivity: List<DailyActivityPoint>,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    onHomeTabSelected: (HomeTab) -> Unit,
    onFilterSelected: (AccountFilter) -> Unit,
    onRefreshTelemetry: () -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onRenameAccount: (MuseAccount, String) -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit,
    appLockEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onExportAccounts: () -> Unit,
    onImportAccounts: () -> Unit,
    onWipeAllData: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // Logo utuh kiriman user (huruf M + nama aplikasi).
        Image(
            painter = painterResource(id = R.drawable.logo_full),
            contentDescription = "Logo muse.ai clone app",
            modifier = Modifier.height(72.dp)
        )
        Text(
            "Kuota tersinkron hanya bila kamu minta (opt-in). " +
                "Isi chat tidak pernah dibaca atau disimpan.",
            style = MaterialTheme.typography.bodySmall
        )
        if (!telemetry.multiProfileSupported) {
            Text(
                "Peringatan: WebView perangkat ini tidak mendukung Multi-Profile, jadi semua akun berbagi sesi login yang sama. Update Android System WebView di Play Store.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HomeTab.entries.forEach { tab ->
                FilterChip(
                    selected = selectedHomeTab == tab,
                    onClick = { onHomeTabSelected(tab) },
                    label = { Text(tab.label) }
                )
            }
        }
        when (selectedHomeTab) {
            HomeTab.ACCOUNTS -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { onFilterSelected(filter) },
                            label = { Text(filter.label) }
                        )
                    }
                }
                val shown = when (selectedFilter) {
                    AccountFilter.ALL -> accounts
                    AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
                    AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(shown) { account ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(account.label, style = MaterialTheme.typography.titleMedium)
                                Text(account.lastOpenedText, style = MaterialTheme.typography.bodySmall)
                                account.usageQuota?.let { q ->
                                    q.weeklyUsedPercent?.let { Text("Weekly: $it% terpakai") }
                                    q.additionalUsedPercent?.let { Text("Additional: $it% terpakai") }
                                    // Peringatan kuota menipis (v1.0.8).
                                    val lowWeekly = (q.weeklyUsedPercent ?: 0) >= 80
                                    val lowAdditional = (q.additionalUsedPercent ?: 0) >= 80
                                    if (lowWeekly || lowAdditional) {
                                        Text(
                                            "Kuota menipis!",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (account.sessionExpired) {
                                    Text("Sesi kedaluwarsa", color = MaterialTheme.colorScheme.error)
                                }
                                account.vmState?.let { Text("VM: $it") }
                                if (account.unreadCount > 0) Text("Pesan baru: ${account.unreadCount}")
                                if (account.pendingApprovalsCount > 0) {
                                    Text("Approval menunggu: ${account.pendingApprovalsCount}")
                                }
                                if (account.id in cookieAccountIds) Text("Cookie tersimpan")
                                if (account.id in warmAccountIds) Text("Aktif di RAM")
                                Row {
                                    Button(onClick = { onOpenAccount(account) }) { Text("Buka") }
                                    TextButton(onClick = { onResetSession(account) }) { Text("Reset") }
                                    TextButton(onClick = { onDeleteAccount(account) }) { Text("Hapus") }
                                }
                            }
                        }
                    }
                }
                Button(onClick = onAddAccountClick, modifier = Modifier.fillMaxWidth()) {
                    Text("Tambah Akun")
                }
            }
            HomeTab.MONITOR -> MonitorPage(
                telemetry = telemetry,
                accounts = accounts,
                onRefreshTelemetry = onRefreshTelemetry,
                appLockEnabled = appLockEnabled,
                onAppLockToggle = onAppLockToggle,
                onExportAccounts = onExportAccounts,
                onImportAccounts = onImportAccounts,
                onWipeAllData = onWipeAllData
            )
            HomeTab.SESSIONS -> SessionsPage(
                accounts = accounts,
                warmAccountIds = warmAccountIds,
                cookieAccountIds = cookieAccountIds,
                onCloseWarmTab = onCloseWarmTab,
                onCloseAllWarmTabs = onCloseAllWarmTabs
            )
        }
    }
}

@Composable
fun MonitorPage(
    telemetry: HomeTelemetry,
    accounts: List<MuseAccount>,
    onRefreshTelemetry: () -> Unit,
    appLockEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onExportAccounts: () -> Unit,
    onImportAccounts: () -> Unit,
    onWipeAllData: () -> Unit
) {
    var showWipeConfirm by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Monitor", style = MaterialTheme.typography.titleLarge)
        Text("Versi aplikasi: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        Text("RAM: ${"%.1f".format(telemetry.deviceRamUsedGb)} / ${"%.1f".format(telemetry.deviceRamTotalGb)} GB (${telemetry.deviceRamPercent}%)")
        Text("Heap aplikasi: ${telemetry.appHeapUsedMb} / ${telemetry.appHeapMaxMb} MB")
        Text("WebView: ${telemetry.webViewVersion}")
        Text(
            if (telemetry.multiProfileSupported) "Multi-Profile: didukung — tiap akun punya cookie sendiri"
            else "Multi-Profile: TIDAK didukung — semua akun berbagi sesi! Update Android System WebView di Play Store, lalu buka lagi aplikasi ini."
        )
        Text("Profil hangat: ${telemetry.warmWebViewCount} • Profil ber-cookie: ${telemetry.cookieProfileCount}")
        Text("muse.ai: ${telemetry.museOnline?.let { if (it) "online" else "offline" } ?: "belum dicek"} ${telemetry.museLatencyMs?.let { "($it ms)" } ?: ""}")
        Text("Diperbarui: ${telemetry.lastUpdatedText}")
        Button(onClick = onRefreshTelemetry) { Text("Perbarui") }
        Text("Ringkasan akun", style = MaterialTheme.typography.titleMedium)
        accounts.forEach { account ->
            Text("${account.label}: ${account.scheduledTasks.size} tugas terjadwal")
            account.scheduledTasks.take(5).forEach { Text("• $it") }
        }
        Text("Pengaturan", style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Kunci aplikasi (sidik jari / PIN)")
            Switch(checked = appLockEnabled, onCheckedChange = onAppLockToggle)
        }
        Text(
            "Bila aktif, aplikasi meminta verifikasi perangkat setiap dibuka dan setelah dijeda lebih dari 30 detik.",
            style = MaterialTheme.typography.bodySmall
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onExportAccounts) { Text("Ekspor Akun") }
            Button(onClick = onImportAccounts) { Text("Impor Akun") }
        }
        Text(
            "Ekspor hanya menyimpan nama dan warna akun — sesi login tidak ikut, jadi akun impor harus login ulang.",
            style = MaterialTheme.typography.bodySmall
        )
        TextButton(onClick = { showWipeConfirm = true }) {
            Text("Hapus Semua Data", color = MaterialTheme.colorScheme.error)
        }
        if (showWipeConfirm) {
            AlertDialog(
                onDismissRequest = { showWipeConfirm = false },
                title = { Text("Hapus semua data?") },
                text = {
                    Text(
                        "Semua akun, sesi login, kuota tersimpan, dan pengaturan akan dihapus. " +
                            "Tindakan ini tidak bisa dibatalkan."
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        showWipeConfirm = false
                        onWipeAllData()
                    }) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { showWipeConfirm = false }) { Text("Batal") }
                }
            )
        }
    }
}

@Composable
fun SessionsPage(
    accounts: List<MuseAccount>,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Sesi", style = MaterialTheme.typography.titleLarge)
        accounts.filter { it.id in warmAccountIds }.forEach { account ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(account.label)
                TextButton(onClick = { onCloseWarmTab(account) }) { Text("Tutup") }
            }
        }
        if (warmAccountIds.isEmpty()) Text("Tidak ada sesi hangat di RAM.")
        Text("Profil ber-cookie: ${cookieAccountIds.size}")
        Button(onClick = onCloseAllWarmTabs) { Text("Tutup Semua Sesi Hangat") }
    }
}
