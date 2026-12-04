package com.mca.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Settings screen (v1.5.3, brief §5): Data only — app lock, data
 * saver, auto quota sync, export / import / erase, plus the
 * Performance section (clear cache, memory boost, sleep all).
 * Everything else moved to its own screen: Profile, Customize,
 * Language, About. Reached from drawer item 5.
 */
@Composable
fun SettingsScreen(
    appLockEnabled: Boolean,
    onAppLockToggle: (Boolean) -> Unit,
    onExportAccounts: () -> Unit,
    onImportAccounts: () -> Unit,
    onWipeAllData: () -> Unit,
    onClearCache: () -> Unit,
    onMemoryBoost: () -> Unit,
    onSleepAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var dataSaver by remember { mutableStateOf(UiPrefs.isDataSaver(context)) }
    var autoQuotaSync by remember { mutableStateOf(UiPrefs.isAutoQuotaSync(context)) }
    var showWipe by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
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
