package com.mca.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig
import com.mca.app.SecurityStatus

/**
 * Home screen (v1.4.0, minimalist).
 *
 * One job: open the right Muse account fast. The layout is a flat
 * list, not a dashboard template — no stat cards with invented
 * numbers, no bento, no glow. The only decoration is the mascot
 * itself (flat navy stage, thin orbit ring), and the only accent
 * is the primary button. Everything on screen is real data.
 *
 * Four tabs: Accounts / Monitor / Sessions / Settings. The account
 * list is compact by default (Settings > density), so many accounts
 * fit on one screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSwitcherScreen(
    accounts: List<MuseAccount>,
    selectedHomeTab: HomeTab,
    selectedFilter: AccountFilter,
    telemetry: HomeTelemetry,
    dailyActivity: List<DailyActivityPoint>,
    warmAccountIds: Set<String>,
    cookieAccountIds: Set<String>,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    securityStatus: SecurityStatus,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit,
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
    val s = LocalAppStrings.current
    val compact = LocalCompact.current
    val verticalGap = if (compact) 12.dp else 16.dp

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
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
                                HomeTab.ACCOUNTS -> s.tabAccounts
                                HomeTab.MONITOR -> s.tabMonitor
                                HomeTab.SESSIONS -> s.tabSessions
                                HomeTab.SETTINGS -> s.tabSettings
                            }
                        )
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        when (selectedHomeTab) {
            HomeTab.ACCOUNTS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
                item { CompactHero(telemetry = telemetry, mascotAnimation = uiSettings.mascotAnimation) }
                if (!telemetry.multiProfileSupported) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                s.singleAccountMode,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }
                item {
                    Text(
                        "${accounts.size} ${s.statAccounts} • " +
                            "${telemetry.warmWebViewCount} ${s.statWarm} • " +
                            "${telemetry.cookieProfileCount} ${s.statCookies}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            SectionHeader(title = s.activityTitle)
                            if (dailyActivity.all { it.count == 0 }) {
                                Text(
                                    s.activityEmpty,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                ActivityChart(points = dailyActivity)
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionHeader(title = s.accountsTitle)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AccountFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { onFilterSelected(filter) },
                                    label = {
                                        Text(
                                            when (filter) {
                                                AccountFilter.ALL -> s.filterAll
                                                AccountFilter.ACTIVE -> s.filterActive
                                                AccountFilter.NEW -> s.filterNew
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
                val visible = when (selectedFilter) {
                    AccountFilter.ALL -> accounts
                    AccountFilter.ACTIVE -> accounts.filter { it.status == AccountStatus.ACTIVE }
                    AccountFilter.NEW -> accounts.filter { it.status == AccountStatus.NEW }
                }
                if (visible.isEmpty()) {
                    item {
                        Text(
                            s.noAccounts,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(visible, key = { _, a -> a.id }) { index, account ->
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(animationSpec = tween(delayMillis = index * 60)) +
                            slideInVertically(
                                animationSpec = tween(delayMillis = index * 60),
                                initialOffsetY = { 16 }
                            )
                    ) {
                        CompactAccountCard(
                            account = account,
                            warm = account.id in warmAccountIds,
                            hasCookie = account.id in cookieAccountIds,
                            compact = compact,
                            onOpen = { onOpenAccount(account) },
                            onReset = { onResetSession(account) },
                            onDelete = { onDeleteAccount(account) }
                        )
                    }
                }
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth()
                            .height(56.dp)
                            .dashedBorder(color = MaterialTheme.colorScheme.primary, cornerRadius = 16.dp)
                            .clickable(onClick = onAddAccountClick)
                            .pressScale(),
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Transparent
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "+ ${s.addAccount}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            HomeTab.MONITOR -> LazyColumn(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
                item {
                    MonitorPage(
                        telemetry = telemetry,
                        accounts = accounts,
                        onRefreshTelemetry = onRefreshTelemetry
                    )
                }
            }
            HomeTab.SESSIONS -> LazyColumn(verticalArrangement = Arrangement.spacedBy(verticalGap)) {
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
            HomeTab.SETTINGS -> SettingsScreen(
                accountsCount = accounts.size,
                uiSettings = uiSettings,
                onUiSettingsChange = onUiSettingsChange,
                onNavigateToTab = onHomeTabSelected,
                updateState = updateState,
                onCheckUpdate = onCheckUpdate,
                onOpenUrl = onOpenUrl,
                securityStatus = securityStatus,
                appLockEnabled = appLockEnabled,
                onAppLockToggle = onAppLockToggle,
                onExportAccounts = onExportAccounts,
                onImportAccounts = onImportAccounts,
                onWipeAllData = onWipeAllData
            )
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
                    s.heroTagline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.75f)
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip(
                        text = if (telemetry.museOnline == true) s.statusOnline else s.statusOffline,
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    )
                    StatusChip(
                        text = "${s.webViewLabel} ${telemetry.webViewVersion}",
                        containerColor = Color.White.copy(alpha = 0.14f),
                        contentColor = Color.White
                    )
                }
            }
        }
    }
}

/** Compact account row: avatar, label, status, quota, one primary action. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactAccountCard(
    account: MuseAccount,
    warm: Boolean,
    hasCookie: Boolean,
    compact: Boolean,
    onOpen: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit
) {
    val s = LocalAppStrings.current
    val pad = if (compact) 12.dp else 16.dp
    Card(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onOpen)
            .pressScale(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(pad)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(40.dp).clip(CircleShape),
                    color = account.accentColor
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            account.initials,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        account.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        account.lastOpenedText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(onClick = onOpen) { Text(s.open) }
            }
            val chips = buildList {
                if (warm) add(s.statusWarm to false)
                if (hasCookie) add(s.statusCookie to false)
                if (account.sessionExpired) add(s.statusExpired to true)
                if (account.unreadCount > 0) add("${s.statusUnread} (${account.unreadCount})" to false)
                if (account.pendingApprovalsCount > 0) add("${s.statusApprovals} (${account.pendingApprovalsCount})" to false)
                val lowQuota = listOfNotNull(
                    account.usageQuota?.weeklyUsedPercent,
                    account.usageQuota?.additionalUsedPercent
                ).any { it >= 80 }
                if (lowQuota) add(s.statusLowQuota to true)
            }
            if (chips.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    chips.forEach { (text, isError) ->
                        StatusChip(
                            text = text,
                            containerColor = if (isError) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            account.usageQuota?.let { quota ->
                Spacer(Modifier.height(10.dp))
                QuotaBar(label = s.quotaWeekly, usedPercent = quota.weeklyUsedPercent)
                QuotaBar(label = s.quotaAdditional, usedPercent = quota.additionalUsedPercent)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = account.vmState?.let { "${s.vmLine}: $it" } ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row {
                    TextButton(onClick = onReset) { Text(s.reset) }
                    TextButton(onClick = onDelete) {
                        Text(s.delete, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun MonitorPage(
    telemetry: HomeTelemetry,
    accounts: List<MuseAccount>,
    onRefreshTelemetry: () -> Unit
) {
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(s.tabMonitor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionHeader(title = s.monitorDevice)
                InfoRow(s.versionLabel, "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow(
                    s.rowRam,
                    "${"%.1f".format(telemetry.deviceRamUsedGb)} / ${"%.1f".format(telemetry.deviceRamTotalGb)} GB (${telemetry.deviceRamPercent}%)"
                )
                InfoRow(s.rowHeap, "${telemetry.appHeapUsedMb} / ${telemetry.appHeapMaxMb} MB")
                InfoRow(s.rowWebViewVersion, telemetry.webViewVersion)
                InfoRow(
                    s.rowMultiProfile,
                    if (telemetry.multiProfileSupported) s.multiProfileOn
                    else "${s.multiProfileOff} — ${s.singleAccountMode}"
                )
                InfoRow(
                    s.rowStorageUsed,
                    "${telemetry.profileStorageBytes / (1024 * 1024)} MB"
                )
                InfoRow(s.rowFreeSpace, "${"%.1f".format(telemetry.deviceFreeGb)} GB")
                InfoRow(
                    s.rowMuseStatus,
                    (telemetry.museOnline?.let { if (it) "online" else "offline" } ?: "—") +
                        (telemetry.museLatencyMs?.let { " ($it ms)" } ?: "")
                )
                InfoRow(s.rowLastUpdated, telemetry.lastUpdatedText)
                Button(
                    onClick = onRefreshTelemetry,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.refresh) }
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
                SectionHeader(title = s.accountsTitle)
                accounts.forEach { account ->
                    Text(
                        "${account.label}: ${account.scheduledTasks.size} ${s.sessionsTitle.lowercase()}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    account.scheduledTasks.take(5).forEach { Text("• $it") }
                }
            }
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
    val s = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(s.tabSessions, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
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
                        s.sessionsEmpty,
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
                            TextButton(onClick = { onCloseWarmTab(account) }) { Text(s.close) }
                        }
                    }
                }
                InfoRow(s.statCookies, cookieAccountIds.size.toString())
                Button(
                    onClick = onCloseAllWarmTabs,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(s.closeAll) }
            }
        }
    }
}
