package com.mca.app

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import androidx.webkit.WebViewCompat
import com.mca.app.ui.HomeTelemetry
import com.mca.app.ui.MuseAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local telemetry only. The only network call is a HEAD probe to
 * https://muse.ai (no body, no cookies, no identifiers). Nothing is
 * sent to any other host.
 */
class TelemetryCollector(private val context: Context) {

    // v1.5.0 (#26): WebView package age, refreshed on every snapshot.
    // Stale when the package was last updated more than 180 days ago.
    // Mapped into HomeTelemetry.webViewStale/webViewLastUpdate in
    // collectLocalSnapshot below (Monitor shows the warning).
    var webViewStale: Boolean = false
        private set
    var webViewLastUpdate: String = "-"
        private set

    fun collectLocalSnapshot(
        multiProfileSupported: Boolean,
        warmWebViewCount: Int,
        cookieProfileCount: Int,
        previous: HomeTelemetry
    ): HomeTelemetry {
        val runtime = Runtime.getRuntime()
        val heapUsedMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)).toInt()
        val heapMaxMb = (runtime.maxMemory() / (1024 * 1024)).toInt().coerceAtLeast(1)
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamBytes = memInfo.totalMem.coerceAtLeast(1L)
        val usedRamBytes = (totalRamBytes - memInfo.availMem).coerceAtLeast(0L)
        val freeGb = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            stat.availableBytes / (1024f * 1024f * 1024f)
        }.getOrDefault(0f)
        val webViewVersion = runCatching {
            WebViewCompat.getCurrentWebViewPackage(context)?.versionName ?: "System WebView"
        }.getOrDefault("System WebView")
        val (stale, lastUpdate) = webViewFreshness()
        webViewStale = stale
        webViewLastUpdate = lastUpdate
        return previous.copy(
            appHeapUsedMb = heapUsedMb,
            appHeapMaxMb = heapMaxMb,
            deviceRamUsedGb = (usedRamBytes / (1024f * 1024f * 1024f)),
            deviceRamTotalGb = (totalRamBytes / (1024f * 1024f * 1024f)),
            deviceRamPercent = ((usedRamBytes * 100L) / totalRamBytes).toInt().coerceIn(0, 100),
            profileStorageBytes = calculateAppWebDataSize(),
            deviceFreeGb = freeGb,
            webViewVersion = webViewVersion,
            webViewStale = stale,
            webViewLastUpdate = lastUpdate,
            multiProfileSupported = multiProfileSupported,
            warmWebViewCount = warmWebViewCount,
            cookieProfileCount = cookieProfileCount,
            lastUpdatedText = formatNow()
        )
    }

    suspend fun probeMuseEndpoint(current: HomeTelemetry): HomeTelemetry =
        withContext(Dispatchers.IO) {
            val startNs = System.nanoTime()
            var online = false
            var statusCode: Int? = null
            var latencyMs: Long? = null
            runCatching {
                val url = URL(MuseAccount.MUSE_BASE_URL)
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 4500
                    readTimeout = 4500
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "MCSafe/1.5")
                }
                try {
                    val code = conn.responseCode
                    statusCode = code
                    online = code in 200..499
                    latencyMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                } finally {
                    conn.disconnect()
                }
            }
            current.copy(
                museOnline = online,
                museLatencyMs = latencyMs,
                museHttpStatus = statusCode,
                isProbing = false,
                lastUpdatedText = formatNow()
            )
        }

    private fun calculateAppWebDataSize(): Long {
        val dataDir = context.applicationInfo.dataDir?.let(::File)
        val webViewDirs = dataDir?.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("app_webview") }
            .orEmpty()
        return (webViewDirs + listOf(context.cacheDir, context.filesDir)).sumOf { dirSize(it) }
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return (file.listFiles() ?: return 0L).sumOf { dirSize(it) }
    }

    /**
     * v1.5.0 (#26): WebView package age. Stale when the package was
     * last updated more than 180 days ago — an outdated WebView is a
     * security risk, since it renders every page including logins.
     * Returns (isStale, last-update date or "-").
     */
    private fun webViewFreshness(): Pair<Boolean, String> {
        val pkg = runCatching {
            WebViewCompat.getCurrentWebViewPackage(context)
        }.getOrNull() ?: return false to "-"
        val lastUpdateMs = pkg.lastUpdateTime
        if (lastUpdateMs <= 0L) return false to "-"
        val stale = System.currentTimeMillis() - lastUpdateMs > STALE_AFTER_MS
        // v1.5.0 — pass 2: month name follows the device locale,
        // not hardcoded Indonesian.
        val text = SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(lastUpdateMs))
        return stale to text
    }

    private fun formatNow(): String =
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

    companion object {
        private const val STALE_AFTER_MS = 180L * 24L * 60L * 60L * 1000L
    }
}
