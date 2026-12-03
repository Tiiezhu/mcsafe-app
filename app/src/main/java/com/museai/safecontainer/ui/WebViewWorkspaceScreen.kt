package com.museai.safecontainer.ui

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Workspace: one WebView per active account. The floating switcher
 * only switches accounts; it never reads page content.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebViewWorkspaceScreen(
    activeAccount: MuseAccount,
    allAccounts: List<MuseAccount>,
    renderEpoch: Int,
    webViewFactory: (Context, MuseAccount, (Int) -> Unit) -> WebView,
    onBackToAccounts: () -> Unit,
    onSwitchAccount: (MuseAccount) -> Unit,
    onSyncUsage: (WebView) -> Unit,
    onWebAction: (String) -> Unit
) {
    var progress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showSwitcher by remember { mutableStateOf(false) }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) wv.goBack() else onBackToAccounts()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBackToAccounts) { Text("← Akun") }
            Text(activeAccount.label, modifier = Modifier.weight(1f))
            TextButton(onClick = { showSwitcher = !showSwitcher }) { Text("Ganti Akun") }
            TextButton(onClick = { webViewRef?.let(onSyncUsage) }) { Text("Sync Kuota") }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
        }
        if (showSwitcher) {
            Column {
                allAccounts.forEach { account ->
                    TextButton(onClick = { showSwitcher = false; onSwitchAccount(account) }) {
                        Text(if (account.id == activeAccount.id) "• ${account.label}" else account.label)
                    }
                }
            }
        }
        // Quick-bar: only triggers a click on a named web element,
        // exactly like the original feature, without reading content.
        Row {
            TextButton(onClick = { onWebAction("hatch-chat-switcher-trigger") }) { Text("Chats") }
            TextButton(onClick = { onWebAction("hatch-nav-search") }) { Text("Search") }
            TextButton(onClick = { onWebAction("hatch-dock-more") }) { Text("Settings") }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            // key(renderEpoch): a renderer crash bumps the epoch and
            // the WebView is recreated from scratch by the factory.
            androidx.compose.runtime.key(renderEpoch) {
                AndroidView(
                    factory = { context ->
                        webViewFactory(context, activeAccount) { progress = it }
                            .also { webViewRef = it }
                    },
                    update = { view -> webViewRef = view },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
    // renderEpoch is intentionally part of the inputs: when the caller
    // bumps it after a renderer crash, this screen recomposes.
}
