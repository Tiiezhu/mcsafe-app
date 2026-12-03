package com.mca.app.ui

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
    pageUrl: String,
    renderEpoch: Int,
    webViewFactory: (Context, MuseAccount, (Int) -> Unit) -> WebView,
    onBackToAccounts: () -> Unit,
    onSwitchAccount: (MuseAccount) -> Unit,
    onSyncUsage: (WebView) -> Unit,
    onBackToMuse: (WebView) -> Unit,
    onLogout: () -> Unit,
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
        // Bilah alamat: sejak v1.0.6 semua https tetap di WebView,
        // jadi user harus bisa melihat sedang di host mana — ini
        // pengaman dari halaman login palsu. Bila host bukan
        // muse.ai, jangan masukkan kredensial di situ; pakai tombol
        // "muse.ai" untuk kembali.
        Row(modifier = Modifier.fillMaxWidth()) {
            val host = runCatching { android.net.Uri.parse(pageUrl).host }.getOrNull()
            val isMuse = host?.lowercase() == "muse.ai"
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    host ?: pageUrl.ifBlank { "memuat…" },
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall
                )
                // R6: peringatan merah saat host bukan muse.ai — jangan
                // masukkan kredensial di halaman seperti itu.
                if (host != null && !isMuse) {
                    Text(
                        "Bukan muse.ai — jangan login di sini!",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.error
                    )
                }
            }
            TextButton(onClick = { webViewRef?.let(onBackToMuse) }) { Text("muse.ai") }
            TextButton(onClick = onLogout) { Text("Logout") }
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
            // key(activeAccount.id, renderEpoch): WAJIB kunci pada id akun.
            // Sebelumnya hanya renderEpoch — factory AndroidView hanya
            // dipanggil sekali saat pertama masuk komposisi, jadi saat
            // ganti akun, factory TIDAK dipanggil lagi dan WebView akun
            // lama tetap tampil (login "nyambung ke akun lama") padahal
            // label header sudah ganti. Dengan kunci id akun, ganti akun
            // membuat ulang AndroidView lewat factory, dan
            // getOrCreateWebView mengembalikan WebView akun itu (yang
            // sudah di-cache, sesinya tetap terjaga). Renderer crash
            // tetap membuat ulang lewat renderEpoch seperti sebelumnya.
            androidx.compose.runtime.key(activeAccount.id, renderEpoch) {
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
