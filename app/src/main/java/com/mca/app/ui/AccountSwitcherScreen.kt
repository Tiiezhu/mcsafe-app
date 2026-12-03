package com.mca.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig

/**
 * Layar utama (v1.3.0): satu kolom gulir yang terstruktur —
 * panggung maskot 3D, statistik, grafik aktivitas, lalu daftar
 * akun. Tidak ada lagi ruang kosong menganga di bawah tombol.
 *
 * Struktur: hero (identitas + status) → statistik → aktivitas
 * 7 hari → akun saya (filter + kartu) → tambah akun → catatan
 * privasi. Tab Akun/Monitor/Sesi jadi satu segmented control
 * di atas, bukan deretan chip yang berantakan.
 */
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
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    Column(modifier = Modifier.fillMaxSize()) {
        // Satu kontrol tab yang rapi, menggantikan deretan chip.
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 16.dp)
        ) {
            HomeTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = selectedHomeTab == tab,
                    onClick = { onHomeTabSelected(tab) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = HomeTab.entries.size
                    ),
                    label = { Text(tab.label) }
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedHomeTab) {
                HomeTab.ACCOUNTS -> {
                    item { HeroCard(telemetry = telemetry) }
                    if (!telemetry.multiProfileSupported) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Text(
                                    "Mode satu akun: WebView perangkat ini tidak mendukung " +
                                        "Multi-Profile, jadi hanya 1 akun yang bisa dipakai di sini. " +
                                        "Update Android System WebView di Play Store untuk multi-akun.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatCard(
                                value = accounts.size.toString(),
                                label = "Akun",
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                value = telemetry.warmWebViewCount.toString(),
                                label = "Sesi hangat",
                                modifier = Modifier.weight(1f)
                            )
                            StatCard(
                                value = telemetry.cookieProfileCount.toString(),
                                label = "Ber-cookie",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            ActivityChart(
                                points = dailyActivity,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "Akun saya",
                                countText = "${accounts.size} akun"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AccountFilter.entries.forEach { filter ->
                                    FilterChip(
                                        selected = selectedFilter == filter,
                                        onClick = { onFilterSelected(filter) },
                                        label = { Text(filter.label) }
                                    )
                                }
                            }
                        }
                    }
                    val shown = when (selectedFilter) {
                        AccountFilter.ALL -> accounts
                        AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
                        AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
                    }
                    itemsIndexed(shown, key = { _, account -> account.id }) { index, account ->
                        AnimatedVisibility(
                            visible = entered,
                            enter = fadeIn(
                                animationSpec = tween(300, delayMillis = index * 70)
                            ) + slideInVertically(
                                animationSpec = tween(300, delayMillis = index * 70)
                            ) { it / 3 }
                        ) {
                            AccountCard(
                                account = account,
                                isWarm = account.id in warmAccountIds,
                                hasCookie = account.id in cookieAccountIds,
                                onOpenAccount = onOpenAccount,
                                onResetSession = onResetSession,
                                onDeleteAccount = onDeleteAccount
                            )
                        }
                    }
                    item {
                        // Tombol tambah akun: kartu garis putus-putus,
                        // jelas terlihat sebagai aksi, bukan tombol polos.
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .dashedBorder(color = MaterialTheme.colorScheme.primary)
                                .clickable(role = Role.Button, onClick = onAddAccountClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "+ Tambah Akun",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    item {
                        Text(
                            "Kuota tersinkron hanya bila kamu minta (opt-in). " +
                                "Isi chat tidak pernah dibaca atau disimpan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp)
                        )
                    }
                }
                HomeTab.MONITOR -> {
                    item {
                        MonitorPage(
                            telemetry = telemetry,
                            accounts = accounts,
                            onRefreshTelemetry = onRefreshTelemetry,
                            appLockEnabled = appLockEnabled,
                            onAppLockToggle = onAppLockToggle,
                            onExportAccounts = onExportAccounts,
                            onImportAccounts = onImportAccounts,
                            onWipeAllData = onWipeAllData
                        )
                    }
                }
                HomeTab.SESSIONS -> {
                    item {
                        SessionsPage(
                            accounts = accounts,
                            warmAccountIds = warmAccountIds,
                            cookieAccountIds = cookieAccountIds,
                            onCloseWarmTab = onCloseWarmTab,
                            onCloseAllWarmTabs = onCloseAllWarmTabs
                        )
                    }
                }
            }
        }
    }
}

/** Panggung identitas: maskot 3D + nama + status layanan. */
@Composable
private fun HeroCard(telemetry: HomeTelemetry) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1730)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF1E40AF), Color(0xFF0A1730))
                    )
                )
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MascotStage()
            Text(
                "MCA App",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                "Semua akun Muse kamu, satu tempat.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f)
            )
            Row(
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val online = telemetry.museOnline
                StatusChip(
                    text = when (online) {
                        true -> "muse.ai online"
                        false -> "muse.ai offline"
                        null -> "muse.ai belum dicek"
                    },
                    containerColor = if (online == false) Color(0xFF7F1D1D)
                    else Color(0xFF14532D),
                    contentColor = Color.White
                )
                StatusChip(
                    text = "WebView ${telemetry.webViewVersion}",
                    containerColor = Color.White.copy(alpha = 0.16f),
                    contentColor = Color.White
                )
            }
        }
    }
}

/** Kartu satu akun: avatar inisial, chip status, bilah kuota, aksi. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountCard(
    account: MuseAccount,
    isWarm: Boolean,
    hasCookie: Boolean,
    onOpenAccount: (MuseAccount) -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Avatar: lingkaran warna akun + inisial.
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(account.accentColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        account.initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        account.lastOpenedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            // Chip status: hanya yang berlaku untuk akun ini.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isWarm) {
                    StatusChip(
                        "Aktif di RAM",
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (hasCookie) {
                    StatusChip(
                        "Cookie tersimpan",
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (account.sessionExpired) {
                    StatusChip(
                        "Sesi kedaluwarsa",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                if (account.unreadCount > 0) {
                    StatusChip(
                        "Pesan baru: ${account.unreadCount}",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                if (account.pendingApprovalsCount > 0) {
                    StatusChip(
                        "Approval menunggu: ${account.pendingApprovalsCount}",
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                account.usageQuota?.let { q ->
                    val lowWeekly = (q.weeklyUsedPercent ?: 0) >= 80
                    val lowAdditional = (q.additionalUsedPercent ?: 0) >= 80
                    if (lowWeekly || lowAdditional) {
                        StatusChip(
                            "Kuota menipis!",
                            MaterialTheme.colorScheme.errorContainer,
                            MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            account.usageQuota?.let { q ->
                q.weeklyUsedPercent?.let { QuotaBar("Weekly", it) }
                q.additionalUsedPercent?.let { QuotaBar("Additional", it) }
            }
            account.vmState?.let {
                Text(
                    "VM: $it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onOpenAccount(account) },
                    modifier = Modifier.weight(1f)
                ) { Text("Buka") }
                TextButton(onClick = { onResetSession(account) }) { Text("Reset") }
                TextButton(onClick = { onDeleteAccount(account) }) { Text("Hapus") }
            }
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Monitor", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeader(title = "Perangkat")
                InfoRow("Versi aplikasi", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow(
                    "RAM",
                    "${"%.1f".format(telemetry.deviceRamUsedGb)} / ${"%.1f".format(telemetry.deviceRamTotalGb)} GB (${telemetry.deviceRamPercent}%)"
                )
                InfoRow("Heap aplikasi", "${telemetry.appHeapUsedMb} / ${telemetry.appHeapMaxMb} MB")
                InfoRow("WebView", telemetry.webViewVersion)
                InfoRow(
                    "Multi-Profile",
                    if (telemetry.multiProfileSupported) "Didukung" else "Tidak didukung — mode satu akun"
                )
                InfoRow(
                    "Profil",
                    "${telemetry.warmWebViewCount} hangat • ${telemetry.cookieProfileCount} ber-cookie"
                )
                InfoRow(
                    "muse.ai",
                    (telemetry.museOnline?.let { if (it) "online" else "offline" } ?: "belum dicek") +
                        (telemetry.museLatencyMs?.let { " ($it ms)" } ?: "")
                )
                InfoRow("Diperbarui", telemetry.lastUpdatedText)
                Button(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Perbarui") }
            }
        }
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SectionHeader(title = "Ringkasan akun")
                accounts.forEach { account ->
                    Text("${account.label}: ${account.scheduledTasks.size} tugas terjadwal")
                    account.scheduledTasks.take(5).forEach { Text("• $it") }
                }
            }
        }
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeader(title = "Pengaturan")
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
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onExportAccounts) { Text("Ekspor Akun") }
                    Button(onClick = onImportAccounts) { Text("Impor Akun") }
                }
                Text(
                    "Ekspor hanya menyimpan nama dan warna akun — sesi login tidak ikut, jadi akun impor harus login ulang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { showWipeConfirm = true }) {
                    Text("Hapus Semua Data", color = MaterialTheme.colorScheme.error)
                }
            }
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
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Sesi", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val warm = accounts.filter { it.id in warmAccountIds }
                if (warm.isEmpty()) {
                    Text(
                        "Tidak ada sesi hangat di RAM.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    warm.forEach { account ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(account.label)
                            TextButton(onClick = { onCloseWarmTab(account) }) { Text("Tutup") }
                        }
                    }
                }
                InfoRow("Profil ber-cookie", cookieAccountIds.size.toString())
                Button(
                    onClick = onCloseAllWarmTabs,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Tutup Semua Sesi Hangat") }
            }
        }
    }
}
