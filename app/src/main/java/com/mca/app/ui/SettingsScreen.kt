package com.mca.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig

const val MCSAFE_GITHUB_URL = "https://github.com/Tiiezhu/mcsafe-app"

/**
 * Settings (v1.5.0). Sections: Profile (account summary + jumps to
 * the standalone Monitor / Sessions / Activity / Stats screens),
 * Appearance (theme, text size, experimental page darkening),
 * Language (auto + 8), Customization (accent, density, mascot
 * animation), Data (app lock, data saver, performance tools,
 * export/import, erase all), About (version, GitHub, update check,
 * auto update check, changelog, privacy).
 *
 * Flat tonal cards, one accent, no decoration that marks no state.
 * UiPrefs-backed rows (text size, data saver, page darkening, auto
 * update check) read/write UiPrefs directly — they are NOT part of
 * UiSettings (Agent C owns that object).
 */
@Composable
fun SettingsScreen(
    accountsCount: Int,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    onNavigateToScreen: (Screen) -> Unit,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit,
    appLockEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onExportAccounts: () -> Unit,
    onImportAccounts: () -> Unit,
    onWipeAllData: () -> Unit,
    onClearCache: () -> Unit,
    onMemoryBoost: () -> Unit,
    onSleepAll: () -> Unit,
    // v1.5.2: side-menu jump — MainActivity passes the section the
    // user picked in the drawer; scroll to it once, then report
    // back so re-entering Settings does not scroll again. The
    // ordinal must match the LazyColumn item order below
    // (Profile 0 … About 5, see SettingsSection in Models.kt).
    initialSection: SettingsSection? = null,
    onInitialSectionShown: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var showChangelog by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showWipe by remember { mutableStateOf(false) }
    // UiPrefs-backed rows (Agent C): local state mirrors the prefs
    // value so the control reflects the tap immediately.
    val context = LocalContext.current
    var forceDarkPage by remember { mutableStateOf(UiPrefs.isForceDarkPage(context)) }
    var dataSaver by remember { mutableStateOf(UiPrefs.isDataSaver(context)) }
    var autoUpdate by remember { mutableStateOf(UiPrefs.isAutoUpdateCheck(context)) }
    var autoQuotaSync by remember { mutableStateOf(UiPrefs.isAutoQuotaSync(context)) }

    val listState = rememberLazyListState()
    LaunchedEffect(initialSection) {
        if (initialSection != null) {
            listState.scrollToItem(initialSection.ordinal)
            onInitialSectionShown()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            // ---- Profil ----
            SectionTitle(s.settings.sectionProfile)
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(44.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "M",
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "MCSafe App",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "$accountsCount ${s.settings.profileAccounts}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                NavRow(s.settings.profileOpenMonitor) { onNavigateToScreen(Screen.Monitor) }
                NavRow(s.settings.profileOpenSessions) { onNavigateToScreen(Screen.Sessions) }
                NavRow(s.misc.activityScreenTitle) { onNavigateToScreen(Screen.Activity) }
                NavRow(s.workspace.statsTitle) { onNavigateToScreen(Screen.Stats) }
                NavRow(s.settings.profileOpenAccounts) { onNavigateToScreen(Screen.Home) }
            }
        }
        item {
            // ---- Tampilan ----
            SectionTitle(s.settings.sectionAppearance)
            SettingsCard {
                Text(
                    s.settings.themeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                ThemeMode.entries.forEach { mode ->
                    RadioRow(
                        label = when (mode) {
                            ThemeMode.SYSTEM -> s.settings.themeSystem
                            ThemeMode.LIGHT -> s.settings.themeLight
                            ThemeMode.DARK -> s.settings.themeDark
                        },
                        selected = uiSettings.themeMode == mode,
                        onClick = { onUiSettingsChange(uiSettings.copy(themeMode = mode)) }
                    )
                }
                Text(
                    s.settings.fontSize,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                listOf(
                    0.85f to s.settings.fontSmall,
                    1f to s.settings.fontNormal,
                    1.15f to s.settings.fontLarge
                ).forEach { (scale, label) ->
                    RadioRow(
                        label = label,
                        // v1.5.1 fix (Bug 3): route the tap through
                        // UiSettings state (which MainActivity persists
                        // and passes to the theme) instead of writing
                        // the pref + local state — that never recomposed
                        // the theme, so the size did nothing.
                        selected = uiSettings.fontScale == scale,
                        onClick = {
                            onUiSettingsChange(uiSettings.copy(fontScale = scale))
                        }
                    )
                }
                SwitchRow(
                    label = s.settings.forceDarkPage,
                    hint = s.settings.forceDarkPageDesc,
                    checked = forceDarkPage,
                    onCheckedChange = {
                        UiPrefs.setForceDarkPage(context, it)
                        forceDarkPage = it
                    }
                )
            }
        }
        item {
            // ---- Bahasa ----
            SectionTitle(s.settings.sectionLanguage)
            SettingsCard {
                Text(
                    s.settings.languageLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                RadioRow(
                    label = s.settings.languageAuto,
                    selected = uiSettings.language == AppLanguage.AUTO,
                    onClick = { onUiSettingsChange(uiSettings.copy(language = AppLanguage.AUTO)) }
                )
                AppLanguage.entries.filter { it != AppLanguage.AUTO }.forEach { lang ->
                    RadioRow(
                        label = lang.displayName,
                        selected = uiSettings.language == lang,
                        onClick = { onUiSettingsChange(uiSettings.copy(language = lang)) }
                    )
                }
            }
        }
        item {
            // ---- Kustomisasi ----
            SectionTitle(s.settings.sectionCustomize)
            SettingsCard {
                Text(
                    s.settings.accentLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppAccent.entries.forEach { accent ->
                        val selected = uiSettings.accent == accent
                        Box(
                            modifier = Modifier.size(36.dp)
                                .clip(CircleShape)
                                .background(accent.lightPrimary)
                                .then(
                                    if (selected) Modifier.border(
                                        2.dp,
                                        MaterialTheme.colorScheme.onSurface,
                                        CircleShape
                                    ) else Modifier
                                )
                                .clickable { onUiSettingsChange(uiSettings.copy(accent = accent)) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Text("✓", color = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                    }
                }
                Text(
                    s.settings.densityLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                RadioRow(
                    label = s.settings.densityCompact,
                    selected = uiSettings.compact,
                    onClick = { onUiSettingsChange(uiSettings.copy(compact = true)) }
                )
                RadioRow(
                    label = s.settings.densityComfortable,
                    selected = !uiSettings.compact,
                    onClick = { onUiSettingsChange(uiSettings.copy(compact = false)) }
                )
                SwitchRow(
                    label = s.settings.mascotAnimationLabel,
                    hint = s.settings.mascotAnimationHint,
                    checked = uiSettings.mascotAnimation,
                    onCheckedChange = { onUiSettingsChange(uiSettings.copy(mascotAnimation = it)) }
                )
            }
        }
        item {
            // ---- Data ----
            SectionTitle(s.workspace.monitorSettings)
            SettingsCard {
                SwitchRow(
                    label = s.workspace.appLock,
                    hint = s.workspace.appLockHint,
                    checked = appLockEnabled,
                    onCheckedChange = onAppLockToggle
                )
                SwitchRow(
                    label = s.settings.dataSaver,
                    hint = s.settings.dataSaverDesc,
                    checked = dataSaver,
                    onCheckedChange = {
                        UiPrefs.setDataSaver(context, it)
                        dataSaver = it
                    }
                )
                SwitchRow(
                    label = s.misc.autoQuotaSync,
                    hint = s.misc.autoQuotaSyncDesc,
                    checked = autoQuotaSync,
                    onCheckedChange = {
                        UiPrefs.setAutoQuotaSync(context, it)
                        autoQuotaSync = it
                    }
                )
                NavRow(s.workspace.exportAccounts, onClick = onExportAccounts)
                NavRow(s.workspace.importAccounts, onClick = onImportAccounts)
                NavRow(s.workspace.wipeAllData, onClick = { showWipe = true })
            }
            Spacer(Modifier.height(12.dp))
            PerformanceSection(
                onClearCache = onClearCache,
                onMemoryBoost = onMemoryBoost,
                onSleepAll = onSleepAll
            )
        }
        item {
            // ---- Tentang ----
            SectionTitle(s.settings.sectionAbout)
            SettingsCard {
                InfoRowText(s.settings.aboutVersion, BuildConfig.VERSION_NAME)
                NavRow(s.settings.aboutGithub) { onOpenUrl(MCSAFE_GITHUB_URL) }
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.settings.aboutCheckUpdate, style = MaterialTheme.typography.bodyLarge)
                        OutlinedButton(
                            onClick = onCheckUpdate,
                            enabled = updateState != UpdateState.Checking
                        ) { Text(if (updateState == UpdateState.Checking) s.settings.updateChecking else s.workspace.refresh) }
                    }
                    when (val state = updateState) {
                        UpdateState.Latest -> Text(
                            s.settings.updateLatest,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        is UpdateState.Available -> {
                            Text(
                                "${s.settings.updateAvailable} ${state.tag}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            OutlinedButton(
                                onClick = { onOpenUrl(state.url) },
                                modifier = Modifier.padding(top = 8.dp)
                            ) { Text(s.settings.updateOpenReleases) }
                        }
                        UpdateState.Failed -> Text(
                            s.settings.updateFailed,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        else -> Unit
                    }
                }
                SwitchRow(
                    label = s.settings.autoUpdate,
                    hint = s.misc.autoUpdateDesc,
                    checked = autoUpdate,
                    onCheckedChange = {
                        UiPrefs.setAutoUpdateCheck(context, it)
                        autoUpdate = it
                    }
                )
                NavRow(s.settings.aboutChangelog) { showChangelog = true }
                NavRow(s.settings.aboutPrivacy) { showPrivacy = true }
            }
        }
    }

    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text(s.settings.changelogTitle) },
            text = {
                Text(
                    "1.5.2 — Glassmorphism home (glass side menu + floating navigation, "
                        + "aurora buttons, mascot banner, loading screen), performance tools "
                        + "moved to Home, 4:3 account grid, Help screen.\n\n" +
                        "1.5.1 — Fix release crash on launch (VerifyError): strings table "
                        + "split into small per-feature groups; no text changed.\n\n" +
                        "1.5.0 — Minimalist 1:1 account grid with Sleep, separate " +
                        "Monitor / Sessions / Activity / Stats screens, " +
                        "account shortcuts, auto quota sync, performance " +
                        "tools (clear cache, memory boost, sleep all), text " +
                        "size, experimental page darkening, data saver.\n\n" +
                        "1.4.0 — MCSafe App rebrand, minimalist home, Settings " +
                        "(theme, 8 languages, accent & density, mascot animation), " +
                        "anti-reversing, GitHub Release publishing.\n\n" +
                        "1.3.0 — Home redesign, 3D mascot hero, activity chart.\n\n" +
                        "1.2.1 — Security hardening (bridge host check, app-lock auth, " +
                        "single-account mode, signature check, import limits).\n\n" +
                        "1.2.0 — Rebrand, new package.\n\n" +
                        "1.0.8 — App lock, low-quota warning, account export/import, " +
                        "erase all data."
                )
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) { Text("OK") }
            }
        )
    }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(s.settings.privacyTitle) },
            text = { Text(s.settings.privacyBody) },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text("OK") }
            }
        )
    }
    if (showWipe) {
        AlertDialog(
            onDismissRequest = { showWipe = false },
            title = { Text(s.workspace.wipeTitle) },
            text = { Text(s.workspace.wipeBody) },
            confirmButton = {
                Button(onClick = { showWipe = false; onWipeAllData() }) { Text(s.workspace.wipeConfirm) }
            },
            dismissButton = {
                TextButton(onClick = { showWipe = false }) { Text(s.accounts.cancel) }
            }
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column { content() }
    }
}

@Composable
private fun NavRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text("›", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RadioRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SwitchRow(
    label: String,
    hint: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRowText(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
