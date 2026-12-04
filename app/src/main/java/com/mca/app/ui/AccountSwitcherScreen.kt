package com.mca.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig

/**
 * Home screen (v1.5.0, minimalist grid).
 *
 * One job: open the right Muse account fast. Accounts are 1:1
 * square cells in an adaptive grid (2 columns on a phone, more
 * on wide screens), each with a Sleep toggle so idle accounts
 * stop holding a warm WebView (RAM). Only two tabs remain —
 * Accounts and Settings; Monitor / Sessions / Activity / Stats
 * are separate screens reached from Settings > Profile.
 *
 * No cookie/RAM status text anywhere on this screen: the only
 * count is "N Aktif • M Sleep". Everything shown is real data.
 */
@Composable
fun AccountSwitcherScreen(
    accounts: List<MuseAccount>,
    selectedHomeTab: HomeTab,
    selectedFilter: AccountFilter,
    telemetry: HomeTelemetry,
    accountStats: Map<String, AccountStats>,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onHomeTabSelected: (HomeTab) -> Unit,
    onFilterSelected: (AccountFilter) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit,
    onSleepToggle: (MuseAccount) -> Unit,
    onEditNote: (MuseAccount, String) -> Unit,
    onNavigateToScreen: (Screen) -> Unit,
    onOpenRooms: () -> Unit,
    appLockEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onExportAccounts: () -> Unit,
    onImportAccounts: () -> Unit,
    onWipeAllData: () -> Unit,
    onClearCache: () -> Unit,
    onMemoryBoost: () -> Unit,
    onSleepAll: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            HomeTab.entries.forEachIndexed { index, tab ->
                SegmentedButton(
                    selected = selectedHomeTab == tab,
                    onClick = { onHomeTabSelected(tab) },
                    shape = SegmentedButtonDefaults.itemShape(
                        index = index,
                        count = HomeTab.entries.size
                    ),
                    label = {
                        Text(
                            when (tab) {
                                HomeTab.ACCOUNTS -> LocalAppStrings.current.nav.tabAccounts
                                HomeTab.SETTINGS -> LocalAppStrings.current.nav.tabSettings
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        when (selectedHomeTab) {
            HomeTab.ACCOUNTS -> AccountsGridHome(
                accounts = accounts,
                selectedFilter = selectedFilter,
                telemetry = telemetry,
                accountStats = accountStats,
                mascotAnimation = uiSettings.mascotAnimation,
                compact = LocalCompact.current,
                onFilterSelected = onFilterSelected,
                onOpenAccount = onOpenAccount,
                onAddAccountClick = onAddAccountClick,
                onResetSession = onResetSession,
                onDeleteAccount = onDeleteAccount,
                onSleepToggle = onSleepToggle,
                onEditNote = onEditNote,
                onOpenRooms = onOpenRooms
            )
            HomeTab.SETTINGS -> SettingsScreen(
                accountsCount = accounts.size,
                uiSettings = uiSettings,
                onUiSettingsChange = onUiSettingsChange,
                onNavigateToScreen = onNavigateToScreen,
                updateState = updateState,
                onCheckUpdate = onCheckUpdate,
                onOpenUrl = onOpenUrl,
                appLockEnabled = appLockEnabled,
                onAppLockToggle = onAppLockToggle,
                onExportAccounts = onExportAccounts,
                onImportAccounts = onImportAccounts,
                onWipeAllData = onWipeAllData,
                onClearCache = onClearCache,
                onMemoryBoost = onMemoryBoost,
                onSleepAll = onSleepAll
            )
        }
    }
}

/** Accounts home: hero, "N Aktif • M Sleep", search, adaptive 1:1 grid. */
@Composable
private fun AccountsGridHome(
    accounts: List<MuseAccount>,
    selectedFilter: AccountFilter,
    telemetry: HomeTelemetry,
    accountStats: Map<String, AccountStats>,
    mascotAnimation: Boolean,
    compact: Boolean,
    onFilterSelected: (AccountFilter) -> Unit,
    onOpenAccount: (MuseAccount) -> Unit,
    onAddAccountClick: () -> Unit,
    onResetSession: (MuseAccount) -> Unit,
    onDeleteAccount: (MuseAccount) -> Unit,
    onSleepToggle: (MuseAccount) -> Unit,
    onEditNote: (MuseAccount, String) -> Unit,
    onOpenRooms: () -> Unit
) {
    val s = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var noteTarget by remember { mutableStateOf<MuseAccount?>(null) }
    var manageTarget by remember { mutableStateOf<MuseAccount?>(null) }

    val filteredByStatus = when (selectedFilter) {
        AccountFilter.ALL -> accounts
        AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
        AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
    }
    val visible = if (query.isBlank()) filteredByStatus
    else filteredByStatus.filter {
        it.label.contains(query, ignoreCase = true) ||
            it.note.contains(query, ignoreCase = true)
    }
    val activeCount = accounts.count { !it.sleeping }
    val sleepCount = accounts.size - activeCount

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // 2 columns on a 360dp phone, more on wide screens/tablets.
        val columns = (maxWidth / 170.dp).toInt().coerceAtLeast(2)
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 8.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                CompactHero(telemetry = telemetry, mascotAnimation = mascotAnimation)
            }
            // Ruang (v1.5.0, Agent B): satu baris kartu di bawah hero.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    modifier = Modifier.fillMaxWidth()
                        .clickable(onClick = onOpenRooms)
                        .pressScale(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Group,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            s.workspace.roomsTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "›",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            if (!telemetry.multiProfileSupported) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            s.workspace.singleAccountMode,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "$activeCount ${s.accounts.statusActive} • $sleepCount ${s.accounts.statusSleep}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionHeader(title = s.accounts.accountsTitle)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AccountFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onFilterSelected(filter) },
                                label = {
                                    Text(
                                        when (filter) {
                                            AccountFilter.ALL -> s.accounts.filterAll
                                            AccountFilter.ACTIVE -> s.accounts.filterActive
                                            AccountFilter.NEW -> s.accounts.filterNew
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(s.accounts.searchAccounts) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (visible.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        s.accounts.noAccounts,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(visible, key = { it.id }) { account ->
                AccountGridCell(
                    account = account,
                    stats = accountStats[account.id],
                    onOpen = { onOpenAccount(account) },
                    onSleepToggle = { onSleepToggle(account) },
                    onEditNote = { noteTarget = account },
                    onLongPress = { manageTarget = account }
                )
            }
            item {
                // "Tambah Akun" as a dashed 1:1 grid cell.
                Surface(
                    modifier = Modifier.aspectRatio(1f)
                        .dashedBorder(color = MaterialTheme.colorScheme.primary, cornerRadius = 16.dp)
                        .clickable(onClick = onAddAccountClick)
                        .pressScale(),
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Transparent
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            "+",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            s.accounts.addAccount,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    noteTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.note) }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            title = { Text(s.accounts.editNote) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(80) },
                    placeholder = { Text(s.accounts.noteHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = { onEditNote(target, text.trim()); noteTarget = null }) {
                    Text(s.accounts.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { noteTarget = null }) { Text(s.accounts.cancel) }
            }
        )
    }
    // Long-press a card: reset the session or delete the account.
    manageTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { manageTarget = null },
            title = { Text(target.label) },
            confirmButton = {
                TextButton(onClick = { onResetSession(target); manageTarget = null }) {
                    Text(s.accounts.reset)
                }
            },
            dismissButton = {
                TextButton(onClick = { onDeleteAccount(target); manageTarget = null }) {
                    Text(s.accounts.delete, color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

/**
 * 1:1 account cell. Tight by design: on a 360dp phone a cell is
 * ~158dp, so the name + note share the header row with the avatar
 * and every row is single-line. Content is ordered so the two
 * buttons always fit.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun AccountGridCell(
    account: MuseAccount,
    stats: AccountStats?,
    onOpen: () -> Unit,
    onSleepToggle: () -> Unit,
    onEditNote: () -> Unit,
    onLongPress: () -> Unit
) {
    val s = LocalAppStrings.current
    val used = account.usageQuota?.weeklyUsedPercent
        ?: account.usageQuota?.additionalUsedPercent
    Card(
        modifier = Modifier.aspectRatio(1f)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .pressScale(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(32.dp).clip(CircleShape),
                    color = account.accentColor
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            account.initials,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (account.note.isNotBlank()) {
                        Text(
                            account.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onEditNote,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = s.accounts.editNote,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip(
                    text = if (account.sleeping) s.accounts.statusSleep else s.accounts.statusActive,
                    containerColor = if (account.sleeping) MaterialTheme.colorScheme.surfaceVariant
                    else Color(0xFF2E7D32),
                    contentColor = if (account.sleeping) MaterialTheme.colorScheme.onSurfaceVariant
                    else Color.White
                )
                if ((used ?: 0) >= 100) {
                    StatusChip(
                        text = s.accounts.quotaExhausted,
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
            if (used != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { used / 100f },
                        modifier = Modifier.weight(1f).height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (used >= 80) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "$used%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = stats?.takeIf { it.lastOpenedAt > 0L }?.let {
                    s.accounts.lastOpened.replace("{t}", formatLastOpened(it.lastOpenedAt))
                } ?: "-",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier.weight(1f).height(30.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text(s.accounts.open, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onSleepToggle,
                    modifier = Modifier.weight(1f).height(30.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text(
                        if (account.sleeping) s.accounts.wakeAccount else s.accounts.sleepAccount,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/** Flat navy hero row: small animated mascot + name + real status. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactHero(telemetry: HomeTelemetry, mascotAnimation: Boolean) {
    val s = LocalAppStrings.current
    Surface(
        color = Color(0xFF0A1730),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MascotStage(
                modifier = Modifier.width(104.dp),
                enabled = mascotAnimation,
                mascotSize = 84.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "MCSafe App",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    s.nav.heroTagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f)
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        text = if (telemetry.museOnline == true) s.nav.statusOnline else s.nav.statusOffline,
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    )
                    StatusChip(
                        text = "${s.nav.webViewLabel} ${telemetry.webViewVersion}",
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Monitor as a standalone screen (v1.5.0: no longer a home tab).
 * Shows device/WebView info plus the stale-WebView warning when
 * the system WebView has not been updated for a long time.
 */
@Composable
fun MonitorPage(
    telemetry: HomeTelemetry,
    accounts: List<MuseAccount>,
    onRefreshTelemetry: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (telemetry.webViewStale) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        s.settings.webViewOutdated,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        s.settings.webViewOutdatedDesc,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    if (telemetry.webViewLastUpdate.isNotBlank()) {
                        Text(
                            telemetry.webViewLastUpdate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeader(title = s.workspace.monitorDevice)
                InfoRow(s.workspace.versionLabel, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow(
                    s.workspace.rowRam,
                    "${"%.1f".format(telemetry.deviceRamUsedGb)} / ${"%.1f".format(telemetry.deviceRamTotalGb)} GB (${telemetry.deviceRamPercent}%)"
                )
                InfoRow(s.workspace.rowHeap, "${telemetry.appHeapUsedMb} / ${telemetry.appHeapMaxMb} MB")
                InfoRow(s.workspace.rowWebViewVersion, telemetry.webViewVersion)
                InfoRow(
                    s.workspace.rowMultiProfile,
                    if (telemetry.multiProfileSupported) s.workspace.multiProfileOn
                    else "${s.workspace.multiProfileOff} — ${s.workspace.singleAccountMode}"
                )
                InfoRow(
                    s.workspace.rowStorageUsed,
                    "${telemetry.profileStorageBytes / (1024 * 1024)} MB"
                )
                InfoRow(s.workspace.rowFreeSpace, "${"%.1f".format(telemetry.deviceFreeGb)} GB")
                InfoRow(
                    s.workspace.rowMuseStatus,
                    (telemetry.museOnline?.let { if (it) "online" else "offline" } ?: "—") +
                        (telemetry.museLatencyMs?.let { " ($it ms)" } ?: "")
                )
                InfoRow(s.workspace.rowLastUpdated, telemetry.lastUpdatedText)
                Button(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.workspace.refresh) }
            }
        }
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SectionHeader(title = s.accounts.accountsTitle)
                accounts.forEach { account ->
                    Text(
                        "${account.label}: ${account.scheduledTasks.size} ${s.workspace.sessionsTitle.lowercase()}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    account.scheduledTasks.take(5).forEach { Text("• $it") }
                }
            }
        }
    }
}

/** Sessions as a standalone screen (v1.5.0: no longer a home tab). */
@Composable
fun SessionsPage(
    accounts: List<MuseAccount>,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    onCloseWarmTab: (MuseAccount) -> Unit,
    onCloseAllWarmTabs: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val warm = accounts.filter { it.id in warmAccountIds }
                if (warm.isEmpty()) {
                    Text(
                        s.workspace.sessionsEmpty,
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
                            TextButton(onClick = { onCloseWarmTab(account) }) { Text(s.workspace.close) }
                        }
                    }
                }
                InfoRow(s.nav.statCookies, cookieAccountIds.size.toString())
                Button(
                    onClick = onCloseAllWarmTabs,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.workspace.closeAll) }
            }
        }
    }
}
