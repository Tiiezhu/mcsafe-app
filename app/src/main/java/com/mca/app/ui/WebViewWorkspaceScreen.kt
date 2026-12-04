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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
    val s = LocalAppStrings.current

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) wv.goBack() else onBackToAccounts()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Bilah atas: satu permukaan tonal yang memisahkan kontrol
        // dari halaman web di bawahnya.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBackToAccounts) { Text("← ${s.workspace.dashboard}") }
                    Text(
                        activeAccount.label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium
                    )
                    TextButton(onClick = { showSwitcher = !showSwitcher }) { Text(s.misc.switchAccount) }
                    TextButton(onClick = { webViewRef?.let(onSyncUsage) }) { Text(s.misc.syncQuota) }
                }
                // Bilah alamat (v1.3.0): satu pil membulat — host di
                // kiri, tombol di kanan. Bila host bukan muse.ai,
                // pil berubah merah dan muncul peringatan; jangan
                // masukkan kredensial di situ, pakai tombol "muse.ai".
                Row(modifier = Modifier.fillMaxWidth()) {
                    val host = runCatching { android.net.Uri.parse(pageUrl).host }.getOrNull()
                    val isMuse = host?.lowercase() == "muse.ai"
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = if (isMuse) MaterialTheme.colorScheme.surfaceVariant
                        else MaterialTheme.colorScheme.errorContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    host ?: pageUrl.ifBlank { s.misc.loading },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isMuse) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onErrorContainer
                                )
                                // R6: peringatan merah saat host bukan muse.ai.
                                if (host != null && !isMuse) {
                                    Text(
                                        s.workspace.notMuseWarning,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                            TextButton(onClick = { webViewRef?.let(onBackToMuse) }) { Text(s.workspace.openInMuse) }
                            TextButton(onClick = onLogout) { Text(s.workspace.logout) }
                        }
                    }
                }
                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                    )
                }
                if (showSwitcher) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        tonalElevation = 4.dp
                    ) {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            allAccounts.forEach { account ->
                                TextButton(onClick = { showSwitcher = false; onSwitchAccount(account) }) {
                                    Text(if (account.id == activeAccount.id) "• ${account.label}" else account.label)
                                }
                            }
                        }
                    }
                }
                // Quick-bar: hanya memicu klik pada elemen web bernama,
                // persis seperti fitur aslinya, tanpa membaca konten.
                // Tiga tombol berbingkai sejajar, bukan teks berantakan.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onWebAction("hatch-chat-switcher-trigger") },
                        modifier = Modifier.weight(1f)
                    ) { Text(s.misc.quickChats) }
                    OutlinedButton(
                        onClick = { onWebAction("hatch-nav-search") },
                        modifier = Modifier.weight(1f)
                    ) { Text(s.misc.quickSearch) }
                    OutlinedButton(
                        onClick = { onWebAction("hatch-dock-more") },
                        modifier = Modifier.weight(1f)
                    ) { Text(s.nav.tabSettings) }
                }
            }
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
