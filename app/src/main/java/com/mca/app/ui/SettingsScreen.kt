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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mca.app.BuildConfig
import com.mca.app.SecurityStatus

const val MCSAFE_GITHUB_URL = "https://github.com/Tiiezhu/mcsafe-app"

/**
 * Settings (v1.4.0). One screen, six sections, each earning its place:
 * Profile (account summary + jumps to Monitor/Sessions/Accounts),
 * Appearance (theme), Language (auto + 8), Customization (accent,
 * density, mascot animation), About (version, GitHub, update check,
 * changelog, privacy), Security (anti-reversing status).
 *
 * Flat tonal cards, one accent, no decoration that marks no state.
 */
@Composable
fun SettingsScreen(
    accountsCount: Int,
    uiSettings: UiSettings,
    onUiSettingsChange: (UiSettings) -> Unit,
    onNavigateToTab: (HomeTab) -> Unit,
    updateState: UpdateState,
    onCheckUpdate: () -> Unit,
    onOpenUrl: (String) -> Unit,
    securityStatus: SecurityStatus,
    appLockEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onExportAccounts: () -> Unit,
    onImportAccounts: () -> Unit,
    onWipeAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    var showChangelog by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showWipe by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            // ---- Profil ----
            SectionTitle(s.sectionProfile)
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
                            "$accountsCount ${s.profileAccounts}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                NavRow(s.profileOpenMonitor) { onNavigateToTab(HomeTab.MONITOR) }
                NavRow(s.profileOpenSessions) { onNavigateToTab(HomeTab.SESSIONS) }
                NavRow(s.profileOpenAccounts) { onNavigateToTab(HomeTab.ACCOUNTS) }
            }
        }
        item {
            // ---- Tampilan ----
            SectionTitle(s.sectionAppearance)
            SettingsCard {
                Text(
                    s.themeLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                ThemeMode.entries.forEach { mode ->
                    RadioRow(
                        label = when (mode) {
                            ThemeMode.SYSTEM -> s.themeSystem
                            ThemeMode.LIGHT -> s.themeLight
                            ThemeMode.DARK -> s.themeDark
                        },
                        selected = uiSettings.themeMode == mode,
                        onClick = { onUiSettingsChange(uiSettings.copy(themeMode = mode)) }
                    )
                }
            }
        }
        item {
            // ---- Bahasa ----
            SectionTitle(s.sectionLanguage)
            SettingsCard {
                Text(
                    s.languageLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 14.dp)
                )
                RadioRow(
                    label = s.languageAuto,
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
            SectionTitle(s.sectionCustomize)
            SettingsCard {
                Text(
                    s.accentLabel,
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
                    s.densityLabel,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                )
                RadioRow(
                    label = s.densityCompact,
                    selected = uiSettings.compact,
                    onClick = { onUiSettingsChange(uiSettings.copy(compact = true)) }
                )
                RadioRow(
                    label = s.densityComfortable,
                    selected = !uiSettings.compact,
                    onClick = { onUiSettingsChange(uiSettings.copy(compact = false)) }
                )
                SwitchRow(
                    label = s.mascotAnimationLabel,
                    hint = s.mascotAnimationHint,
                    checked = uiSettings.mascotAnimation,
                    onCheckedChange = { onUiSettingsChange(uiSettings.copy(mascotAnimation = it)) }
                )
            }
        }
        item {
            // ---- Data ----
            SectionTitle(s.monitorSettings)
            SettingsCard {
                SwitchRow(
                    label = s.appLock,
                    hint = s.appLockHint,
                    checked = appLockEnabled,
                    onCheckedChange = onAppLockToggle
                )
                NavRow(s.exportAccounts, onClick = onExportAccounts)
                NavRow(s.importAccounts, onClick = onImportAccounts)
                NavRow(s.wipeAllData, onClick = { showWipe = true })
            }
        }
        item {
            // ---- Tentang ----
            SectionTitle(s.sectionAbout)
            SettingsCard {
                InfoRowText(s.aboutVersion, BuildConfig.VERSION_NAME)
                NavRow(s.aboutGithub) { onOpenUrl(MCSAFE_GITHUB_URL) }
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.aboutCheckUpdate, style = MaterialTheme.typography.bodyLarge)
                        OutlinedButton(
                            onClick = onCheckUpdate,
                            enabled = updateState != UpdateState.Checking
                        ) { Text(if (updateState == UpdateState.Checking) s.updateChecking else s.refresh) }
                    }
                    when (val state = updateState) {
                        UpdateState.Latest -> Text(
                            s.updateLatest,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        is UpdateState.Available -> {
                            Text(
                                "${s.updateAvailable} ${state.tag}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            OutlinedButton(
                                onClick = { onOpenUrl(state.url) },
                                modifier = Modifier.padding(top = 8.dp)
                            ) { Text(s.updateOpenReleases) }
                        }
                        UpdateState.Failed -> Text(
                            s.updateFailed,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        else -> Unit
                    }
                }
                NavRow(s.aboutChangelog) { showChangelog = true }
                NavRow(s.aboutPrivacy) { showPrivacy = true }
            }
        }
        item {
            // ---- Keamanan ----
            SectionTitle(s.sectionSecurity)
            SettingsCard {
                SecurityRow(s.securitySignature, ok = true)
                SecurityRow(s.securityAntiDebug, ok = true)
                SecurityRow(s.securityObfuscation, ok = true)
                SecurityRow(s.securityRoot, ok = !securityStatus.rooted)
                SecurityRow(s.securityEmulator, ok = !securityStatus.emulator)
                Text(
                    s.securityNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showChangelog) {
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text(s.changelogTitle) },
            text = {
                Text(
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
            title = { Text(s.privacyTitle) },
            text = { Text(s.privacyBody) },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) { Text("OK") }
            }
        )
    }
    if (showWipe) {
        AlertDialog(
            onDismissRequest = { showWipe = false },
            title = { Text(s.wipeTitle) },
            text = { Text(s.wipeBody) },
            confirmButton = {
                Button(onClick = { showWipe = false; onWipeAllData() }) { Text(s.wipeConfirm) }
            },
            dismissButton = {
                TextButton(onClick = { showWipe = false }) { Text(s.cancel) }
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

@Composable
private fun SecurityRow(label: String, ok: Boolean) {
    val s = LocalAppStrings.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(
            text = if (ok) s.securityOk else s.securityWarning,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
        )
    }
}
