package com.mca.app

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.AppStrings
import com.mca.app.ui.MuseAccount
import com.mca.app.ui.UiPrefs
import com.mca.app.ui.MuseUsageQuota
import com.mca.app.ui.appStringsFor
import java.util.Locale
import org.json.JSONObject

/**
 * Hardened multi-profile WebView pool. Clean-room implementation:
 * written from the feature specification only.
 *
 * Differences from the original Muse Multi:
 * - No window.fetch override, no Notification hook, no reading of
 *   chat/message content, no 140-char preview.
 * - Quota JS runs only on host muse.ai, discovers the
 *   fetchSubscriptionAction id dynamically, and has NO hardcoded
 *   fallback action id.
 * - Downloads: https only, and the session Cookie header is sent
 *   ONLY to muse.ai itself, never to another host.
 * - v1.0.6: all https navigations stay in the WebView (like the
 *   original app). The host allowlist (v1.0.0/v1.0.1) broke login:
 *   muse.ai's logged-out flow redirects to hosts outside the list,
 *   so "Buka" opened the external browser and the in-app WebView
 *   stayed empty. Quota JS is still injected only on muse.ai.
 */
class SafeWebViewManager {

    // v1.5.0 — pass 2: toasts from the same AppStrings table as the
    // UI (language pref, AUTO = device locale, fallback Indonesian).
    private fun stringsFor(context: Context): AppStrings {
        val code = runCatching { AccountRepository(context).getLanguageCode() }
            .getOrDefault(AppLanguage.AUTO.code)
        val language = AppLanguage.fromCode(code)
        val resolved = when (language) {
            AppLanguage.AUTO ->
                AppLanguage.fromDeviceLocale(Locale.getDefault().toLanguageTag())
                    ?: AppLanguage.ID
            else -> language
        }
        return appStringsFor(resolved)
    }
    private val cachedWebViews = LinkedHashMap<String, WebView>(4, 0.75f, true)
    private val progressCallbacks = mutableMapOf<String, (Int) -> Unit>()
    private val usageCallbacks = mutableMapOf<String, (MuseUsageQuota, Boolean) -> Unit>()
    private val syncFailedCallbacks = mutableMapOf<String, () -> Unit>()
    private val rendererGoneCallbacks = mutableMapOf<String, () -> Unit>()
    private val sessionStatusCallbacks = mutableMapOf<String, (String?, String?, Boolean) -> Unit>()
    private val incomingMessageCallbacks = mutableMapOf<String, () -> Unit>()
    private val approvalsCallbacks = mutableMapOf<String, (Int) -> Unit>()
    private val scheduledTasksCallbacks = mutableMapOf<String, (List<String>) -> Unit>()
    private val pageUrlCallbacks = mutableMapOf<String, (String) -> Unit>()
    // v1.5.0 Sleep: ids whose WebView was destroyed to free RAM.
    // The profile (cookies/session) is NOT touched — waking only
    // rebuilds the WebView on next open.
    private val sleepingAccountIds = mutableSetOf<String>()
    // v1.5.0 audit fix (#9): accounts whose first muse.ai page load
    // already triggered an automatic quota sync. Cleared when the
    // WebView is destroyed, so a rebuilt WebView syncs again.
    private val autoSyncedAccountIds = mutableSetOf<String>()
    // Labels + app context for the session-expired notification.
    private val accountLabels = mutableMapOf<String, String>()
    private val sessionExpiredNotified = mutableSetOf<String>()
    private var appContext: Context? = null

    fun setAccountEventCallbacks(
        accountId: String,
        onSessionStatus: (vmState: String?, vmName: String?, expired: Boolean) -> Unit,
        onIncomingMessage: () -> Unit,
        onApprovalsUpdated: (Int) -> Unit,
        onScheduledTasksUpdated: (List<String>) -> Unit,
        onPageUrl: (String) -> Unit = {}
    ) {
        sessionStatusCallbacks[accountId] = onSessionStatus
        incomingMessageCallbacks[accountId] = onIncomingMessage
        approvalsCallbacks[accountId] = onApprovalsUpdated
        scheduledTasksCallbacks[accountId] = onScheduledTasksUpdated
        pageUrlCallbacks[accountId] = onPageUrl
    }

    fun triggerWebAction(accountId: String, testId: String): Boolean {
        val webView = cachedWebViews[accountId] ?: return false
        val safeId = JSONObject.quote(testId)
        webView.post {
            webView.evaluateJavascript(
                "(function(){var el=document.querySelector('[data-testid='+$safeId+']');if(el){el.click();return true;}return false;})()",
                null
            )
        }
        return true
    }

    val isMultiProfileSupported: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    val warmAccountIds: Set<String>
        get() = cachedWebViews.keys.toSet()

    val warmCount: Int
        get() = cachedWebViews.size

    fun accountsWithCookies(accountIds: List<String>): Set<String> {
        if (!isMultiProfileSupported) return emptySet()
        val store = ProfileStore.getInstance()
        return buildSet {
            accountIds.forEach { id ->
                val hasCookie = runCatching {
                    store.getProfile(id)?.cookieManager?.hasCookies() == true
                }.getOrDefault(false)
                if (hasCookie) add(id)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(
        context: Context,
        account: MuseAccount,
        onProgressChanged: (Int) -> Unit,
        onUsageCaptured: (MuseUsageQuota, isManual: Boolean) -> Unit,
        onUsageSyncFailed: () -> Unit,
        onRendererGone: () -> Unit,
        onShowFileChooser: (
            filePathCallback: ValueCallback<Array<Uri>>,
            fileChooserParams: WebChromeClient.FileChooserParams
        ) -> Boolean
    ): WebView {
        appContext = context.applicationContext
        accountLabels[account.id] = account.label
        // Opening an account wakes it by definition.
        sleepingAccountIds.remove(account.id)
        progressCallbacks[account.id] = onProgressChanged
        usageCallbacks[account.id] = onUsageCaptured
        syncFailedCallbacks[account.id] = onUsageSyncFailed
        rendererGoneCallbacks[account.id] = onRendererGone
        pauseOtherWebViews(exceptId = account.id)

        cachedWebViews[account.id]?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
            existing.post {
                existing.resumeTimers()
                existing.onResume()
                if (existing.url.isNullOrBlank() || existing.url == "about:blank") {
                    existing.loadUrl(account.targetUrl)
                }
            }
            return existing
        }

        evictOldestWarmIfNeeded(exceptId = account.id)
        if (isMultiProfileSupported) {
            ProfileStore.getInstance().getOrCreateProfile(account.id)
        }

        val webView = WebView(context).apply {
            configureIsolatedProfile(this, account.id)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(0xFF0A1730.toInt())
            isVerticalScrollBarEnabled = true
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    (v as? WebView)?.onResume()
                }
                override fun onViewDetachedFromWindow(v: View) {
                    (v as? WebView)?.onPause()
                }
            })

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                // Login butuh IndexedDB (Google/Apple/Meta OAuth).
                databaseEnabled = true
                cacheMode = WebSettings.LOAD_DEFAULT
                allowFileAccess = false
                allowContentAccess = false
                mediaPlaybackRequiresUserGesture = true
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                // Safe Browsing aktif eksplisit (default-nya memang aktif,
                // tapi dengan semua https di WebView ini adalah satu-satunya
                // pelindung phishing/malware untuk tautan arbitrer).
                safeBrowsingEnabled = true
                // v1.5.0 (#23): darken the page when the user enabled
                // "Darken page (experimental)" in Settings. Only when
                // the WebView supports algorithmic darkening; when it
                // does not, stay silent (no fallback).
                if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                    WebSettingsCompat.setAlgorithmicDarkeningAllowed(
                        this, UiPrefs.isForceDarkPage(context)
                    )
                }
                useWideViewPort = true
                loadWithOverviewMode = true
                setSupportZoom(true)
                builtInZoomControls = true
                displayZoomControls = false
            }

            addJavascriptInterface(SafeUsageBridge(account.id), "SafeContainerBridge")

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    // v1.0.6: SEMUA https tetap di dalam WebView. Pendekatan
                    // allowlist (v1.0.0: hanya muse.ai; v1.0.1: + host login
                    // Google/Apple/Meta) GAGAL di praktik: alur login
                    // muse.ai saat belum login me-redirect ke host di luar
                    // daftar, sehingga "Buka" malah membuka browser luar
                    // dan WebView di aplikasi tetap kosong — login tidak
                    // pernah bisa selesai di dalam aplikasi. Ini sama
                    // dengan perilaku aplikasi aslinya. Yang tetap dijaga:
                    // JS kuota HANYA disuntik di muse.ai (onPageFinished),
                    // bridge hanya menulis angka kuota/hitungan (tidak ada
                    // method yang mengembalikan cookie/token), dan unduhan
                    // hanya mengirim Cookie ke muse.ai. Trade-off: tautan
                    // di dalam chat yang mengarah ke situs lain kini
                    // terbuka di WebView yang sama — jangan login ke
                    // layanan lain dari tautan chat; pakai browser luar
                    // untuk itu.
                    if (uri.scheme?.lowercase() == "https") return false
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                    return true
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    super.onPageStarted(view, url, favicon)
                    pageUrlCallbacks[account.id]?.invoke(url ?: "")
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    pageUrlCallbacks[account.id]?.invoke(url ?: "")
                    if (view != null && isMuseHost(Uri.parse(url ?: "").host)) {
                        view.evaluateJavascript(QUOTA_OBSERVER_JS, null)
                        // v1.5.0 audit fix (#9): automatic quota sync must
                        // actually fire. It was only called from
                        // Activity.onCreate, when no WebView is warm yet,
                        // so the toggle never did anything. Sync once per
                        // WebView, on its first muse.ai page load, with
                        // isManual=false so a logged-out account fails
                        // silently instead of toasting on every load.
                        if (autoSyncedAccountIds.add(account.id)) {
                            val ctx = appContext
                            if (ctx != null && UiPrefs.isAutoQuotaSync(ctx) &&
                                (!UiPrefs.isDataSaver(ctx) || QuotaSync.isOnWifi(ctx))
                            ) {
                                scanUsageNow(view, isManual = false)
                            }
                        }
                    }
                }

                // Sebelumnya halaman error diam-diam hitam. Tampilkan
                // alasannya supaya user bisa melapor dan kami bisa memperbaiki.
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: android.webkit.WebResourceError?
                ) {
                    if (request?.isForMainFrame != true) return
                    val msg = error?.description?.toString().orEmpty()
                    Toast.makeText(
                        context,
                        stringsFor(context).toasts.toastLoadFailed
                            .replace("{n}", "${request.url.host}")
                            .replace("{t}", msg),
                        Toast.LENGTH_LONG
                    ).show()
                }

                // Safe Browsing: jangan pernah lanjut diam-diam ke situs
                // yang ditandai berbahaya — kembali ke halaman aman.
                override fun onSafeBrowsingHit(
                    view: WebView?,
                    request: WebResourceRequest?,
                    threatType: Int,
                    callback: android.webkit.SafeBrowsingResponse?
                ) {
                    Toast.makeText(
                        context,
                        stringsFor(context).toasts.toastSafeBrowsingBlocked,
                        Toast.LENGTH_LONG
                    ).show()
                    callback?.backToSafety(false)
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    destroyWebView(account.id, clearCache = false)
                    rendererGoneCallbacks[account.id]?.invoke()
                    return true
                }
            }

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    progressCallbacks[account.id]?.invoke(newProgress)
                }

                override fun onShowFileChooser(
                    webView: WebView?,
                    filePathCallback: ValueCallback<Array<Uri>>?,
                    fileChooserParams: FileChooserParams?
                ): Boolean {
                    if (filePathCallback == null || fileChooserParams == null) return false
                    // File chooser hanya dari halaman muse.ai (R4): situs
                    // lain di WebView ini tidak boleh memicu pilih file.
                    val host = runCatching {
                        Uri.parse(webView?.url).host?.lowercase()
                    }.getOrNull()
                    if (host != MuseAccount.MUSE_HOST) {
                        Toast.makeText(
                            context,
                            stringsFor(context).toasts.toastFileChooserMuseOnly,
                            Toast.LENGTH_SHORT
                        ).show()
                        return false
                    }
                    return onShowFileChooser(filePathCallback, fileChooserParams)
                }
            }

            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                enqueueDownload(
                    context = context,
                    profileId = account.id,
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimetype
                )
            }
        }

        cachedWebViews[account.id] = webView
        // BUG v1.0.0/v1.0.1: WebView baru TIDAK PERNAH loadUrl — hanya
        // jalur WebView lama (cached) yang memuat targetUrl bila kosong.
        // Akibatnya klik "Buka" pertama kali menampilkan WebView kosong
        // berlatar gelap (blackscreen) selamanya. Perbaiki: muat muse.ai
        // segera setelah WebView baru dibuat.
        webView.loadUrl(account.targetUrl)
        return webView
    }

    // Exact host only (Inferway review finding #4): subdomains such as
    // a compromised evil.muse.ai must NOT stay inside the logged-in
    // WebView. The injected JS already checks hostname === 'muse.ai'.
    private fun isMuseHost(host: String?): Boolean {
        if (host == null) return false
        return host.lowercase() == MuseAccount.MUSE_HOST
    }

    private fun configureIsolatedProfile(webView: WebView, profileId: String) {
        if (isMultiProfileSupported) {
            ProfileStore.getInstance().getOrCreateProfile(profileId)
            WebViewCompat.setProfile(webView, profileId)
            val profile = ProfileStore.getInstance().getProfile(profileId)
            profile?.cookieManager?.setAcceptCookie(true)
            // Third-party cookies ON: login Google/Apple/Meta (OAuth)
            // membutuhkannya. Ini mengembalikan perilaku versi asli;
            // trade-off dicatat di SECURITY.md.
            profile?.cookieManager?.setAcceptThirdPartyCookies(webView, true)
        } else {
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(webView, true)
        }
    }

    private fun enqueueDownload(
        context: Context,
        profileId: String,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    ) {
        val uri = Uri.parse(url)
        // HTTPS only, dan HANYA dari muse.ai (R3): halaman lain di
        // WebView ini tidak boleh memicu unduhan file arbitrer.
        if (uri.scheme?.lowercase() != "https") {
            Toast.makeText(context, stringsFor(context).toasts.toastDownloadHttpsOnly, Toast.LENGTH_SHORT).show()
            return
        }
        val toMuse = isMuseHost(uri.host)
        if (!toMuse) {
            Toast.makeText(context, stringsFor(context).toasts.toastDownloadMuseOnly, Toast.LENGTH_SHORT).show()
            return
        }
        runCatching {
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            // Cookie is attached ONLY when downloading from muse.ai
            // itself. Never to any other host.
            val cookie = if (isMultiProfileSupported) {
                runCatching { ProfileStore.getInstance().getProfile(profileId) }
                    .getOrNull()?.cookieManager?.getCookie(url)
            } else {
                CookieManager.getInstance().getCookie(url)
            }
            val request = DownloadManager.Request(uri).apply {
                setMimeType(mimeType)
                if (!cookie.isNullOrBlank()) addRequestHeader("Cookie", cookie)
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                setTitle(fileName)
                setDescription(stringsFor(context).notifications.downloadDescription)
                setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            Toast.makeText(context, stringsFor(context).toasts.toastDownloading.replace("{n}", fileName), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, stringsFor(context).toasts.toastDownloadFailed, Toast.LENGTH_SHORT).show()
        }
    }

    fun pauseOtherWebViews(exceptId: String? = null) {
        cachedWebViews.forEach { (id, webView) ->
            if (id != exceptId) runCatching { webView.onPause() }
        }
    }

    fun pauseAllWebViews() = pauseOtherWebViews(exceptId = null)

    fun resumeActiveWebView(accountId: String) {
        cachedWebViews[accountId]?.let { runCatching { it.onResume() } }
    }

    // ---- Sleep / memori (v1.5.0) ----
    // Tidur = hancurkan WebView-nya saja (RAM bebas). Profil WebView
    // (cookie/sesi) TIDAK disentuh, jadi login tetap hidup dan akun
    // bangun dengan membuat WebView baru saat dibuka lagi.

    fun sleepAccount(accountId: String) {
        sleepingAccountIds.add(accountId)
        destroyWebView(accountId, clearCache = false)
    }

    fun wakeAccount(accountId: String) {
        // The marker is the only state: the WebView itself is rebuilt
        // lazily by getOrCreateWebView the next time the account opens.
        sleepingAccountIds.remove(accountId)
    }

    fun sleepAllAccounts() {
        cachedWebViews.keys.toList().forEach { sleepAccount(it) }
    }

    /** Warm WebView for QuotaSync; null when the account is cold/asleep. */
    fun getCachedWebView(accountId: String): WebView? = cachedWebViews[accountId]

    /** Apply the force-dark setting to every warm WebView right now. */
    fun applyForceDarkToAll(enabled: Boolean) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) return
        cachedWebViews.values.forEach { webView ->
            runCatching {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, enabled)
            }
        }
    }

    /**
     * Bersihkan Cache (v1.5.0): cache WebView semua akun hangat +
     * isi cacheDir aplikasi. Cookie, WebStorage, dan sesi login TIDAK
     * disentuh — ini bukan logout. Berjalan aman bila belum ada
     * WebView (appContext null): bagian cacheDir dilewati saja.
     */
    fun clearCache() {
        cachedWebViews.values.forEach { webView ->
            runCatching { webView.clearCache(true) }
        }
        appContext?.cacheDir?.let { dir ->
            runCatching { deleteCacheContents(dir) }
        }
    }

    // Deletes files under [dir] (and empties subdirs); the dir itself
    // and everything outside it is untouched.
    private fun deleteCacheContents(dir: java.io.File) {
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) deleteCacheContents(child)
            else runCatching { child.delete() }
        }
    }

    private fun evictOldestWarmIfNeeded(exceptId: String) {
        while (cachedWebViews.size >= MAX_WARM_WEBVIEWS) {
            val victim = cachedWebViews.keys.firstOrNull { it != exceptId } ?: break
            destroyWebView(victim, clearCache = false)
        }
    }

    fun flushAllCookies() {
        if (isMultiProfileSupported) {
            val store = ProfileStore.getInstance()
            cachedWebViews.keys.forEach { id ->
                runCatching { store.getProfile(id)?.cookieManager?.flush() }
            }
        } else {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    fun destroyWebView(profileId: String, clearCache: Boolean = true) {
        autoSyncedAccountIds.remove(profileId)
        // Audit (v1.5.3, S6): clear ALL callback maps, not 4 of 9 —
        // a stale session/approvals callback would fire into a
        // destroyed WebView's account after a profile reset.
        progressCallbacks.remove(profileId)
        usageCallbacks.remove(profileId)
        syncFailedCallbacks.remove(profileId)
        rendererGoneCallbacks.remove(profileId)
        sessionStatusCallbacks.remove(profileId)
        incomingMessageCallbacks.remove(profileId)
        approvalsCallbacks.remove(profileId)
        scheduledTasksCallbacks.remove(profileId)
        pageUrlCallbacks.remove(profileId)
        val webView = cachedWebViews.remove(profileId) ?: return
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.loadUrl("about:blank")
        webView.clearHistory()
        if (clearCache) webView.clearCache(true)
        webView.removeAllViews()
        webView.destroy()
    }

    /**
     * Logout akun ini saja: hapus cookie + data web profilnya, lalu
     * muat ulang muse.ai sehingga muncul halaman login. Profilnya
     * sendiri TIDAK dihapus dan WebView-nya TIDAK dihancurkan —
     * beda dengan resetOrDeleteProfile yang menghapus semuanya.
     * Akun lain tidak kena, karena yang dibersihkan hanya cookie
     * dan storage profil ini.
     *
     * R1: removeAllCookies itu asinkron — muat ulang HANYA setelah
     * callback-nya jalan, supaya halaman tidak sempat dimuat dengan
     * cookie lama.
     */
    fun logoutAccount(accountId: String) {
        // After logout + re-login the next page load may auto-sync again.
        autoSyncedAccountIds.remove(accountId)
        val webView = cachedWebViews[accountId] ?: return
        val reload = { webView.loadUrl(MuseAccount.MUSE_BASE_URL) }
        if (isMultiProfileSupported) {
            val profile = runCatching {
                ProfileStore.getInstance().getProfile(accountId)
            }.getOrNull()
            if (profile == null) {
                reload()
                return
            }
            profile.cookieManager.removeAllCookies { reload() }
            profile.cookieManager.flush()
            profile.webStorage?.deleteAllData()
        } else {
            CookieManager.getInstance().removeAllCookies { reload() }
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
    }

    fun resetOrDeleteProfile(profileId: String) {
        // Audit fix: a reset account must be able to notify about a
        // later expiry again, and must not stay marked sleeping.
        sessionExpiredNotified.remove(profileId)
        sleepingAccountIds.remove(profileId)
        destroyWebView(profileId, clearCache = true)
        if (isMultiProfileSupported) {
            val profileStore = ProfileStore.getInstance()
            val profile = runCatching { profileStore.getProfile(profileId) }.getOrNull()
            if (profile != null) {
                profile.cookieManager.removeAllCookies(null)
                profile.cookieManager.flush()
                profile.webStorage.deleteAllData()
                runCatching { profileStore.deleteProfile(profileId) }
            }
        } else {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
        }
    }

    fun destroyAll() {
        cachedWebViews.keys.toList().forEach { destroyWebView(it, clearCache = false) }
    }

    /**
     * Quota sync. [isManual] = true for the explicit sync action
     * (a failed sync toasts "login first"); false for the automatic
     * first-load sync, which must stay silent on a logged-out
     * account (v1.5.0 #9). Audit (v1.5.3, S5): the two old
     * near-duplicate functions are one function with this flag.
     */
    fun scanUsageNow(webView: WebView, isManual: Boolean = true) {
        webView.evaluateJavascript(QUOTA_OBSERVER_JS) {
            webView.evaluateJavascript(
                "window.__safeSyncUsageNow && window.__safeSyncUsageNow($isManual)", null
            )
        }
    }

    /**
     * Minimal bridge: quota numbers, a sync-failure signal, and generic
     * session status. No method returns a cookie or token, and no
     * method accepts or returns message content.
     *
     * H3: addJavascriptInterface itu per-WebView, bukan per-origin —
     * halaman mana pun di WebView ini bisa memanggil bridge. Karena
     * itu SETIAP method memeriksa dulu apakah WebView sedang di host
     * muse.ai; dari host lain, panggilan diabaikan diam-diam.
     */
    private inner class SafeUsageBridge(private val accountId: String) {
        private fun isOnMuseHost(): Boolean =
            runCatching {
                Uri.parse(cachedWebViews[accountId]?.url).host?.lowercase() ==
                    MuseAccount.MUSE_HOST
            }.getOrDefault(false)

        @JavascriptInterface
        fun onUsageParsed(jsonPayload: String, isManual: Boolean) {
            if (!isOnMuseHost()) return
            val parsed = runCatching {
                val obj = JSONObject(jsonPayload)
                MuseUsageQuota(
                    planName = obj.optString("planName", "").trim().take(40),
                    weeklyUsedPercent = obj.optInt("weeklyUsedPercent", -1)
                        .takeIf { it in 0..100 },
                    weeklyResetText = obj.optString("weeklyResetText", "").trim().take(40),
                    additionalUsedPercent = obj.optInt("additionalUsedPercent", -1)
                        .takeIf { it in 0..100 },
                    additionalLeftText = obj.optString("additionalLeftText", "").trim().take(40),
                    additionalPermanent = obj.optBoolean("additionalPermanent", false),
                    syncedAtEpochMs = System.currentTimeMillis()
                )
            }.getOrNull() ?: return
            if (parsed.weeklyUsedPercent == null && parsed.additionalUsedPercent == null) return
            val webView = cachedWebViews[accountId]
            if (webView != null) webView.post { usageCallbacks[accountId]?.invoke(parsed, isManual); Unit }
            else usageCallbacks[accountId]?.invoke(parsed, isManual)
        }

        @JavascriptInterface
        fun onSyncFailed() {
            if (!isOnMuseHost()) return
            val webView = cachedWebViews[accountId]
            if (webView != null) webView.post { syncFailedCallbacks[accountId]?.invoke(); Unit }
            else syncFailedCallbacks[accountId]?.invoke()
        }

        @JavascriptInterface
        fun onSessionStatus(vmState: String?, vmName: String?, expired: Boolean) {
            if (!isOnMuseHost()) return
            val cleanState = vmState?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            val cleanName = vmName?.trim()?.take(40)?.takeIf { it.isNotEmpty() }
            // v1.5.0 (#8): notify once per expiry — only on the
            // false -> true transition, so a still-expired session
            // does not spam a notification on every page load.
            if (expired) {
                if (sessionExpiredNotified.add(accountId)) {
                    val ctx = appContext
                    val label = accountLabels[accountId]
                    if (ctx != null && label != null) {
                        MuseNotificationHelper.showSessionExpired(ctx, accountId, label)
                    }
                }
            } else {
                sessionExpiredNotified.remove(accountId)
            }
            val webView = cachedWebViews[accountId]
            val block: () -> Unit = { sessionStatusCallbacks[accountId]?.invoke(cleanState, cleanName, expired); Unit }
            if (webView != null) webView.post(block) else block()
        }

        // Generic signals only: counts are computed in JS from element
        // counts, and no message text is ever passed to native code.
        @JavascriptInterface
        fun onIncomingMessage() {
            if (!isOnMuseHost()) return
            val webView = cachedWebViews[accountId]
            val block: () -> Unit = { incomingMessageCallbacks[accountId]?.invoke(); Unit }
            if (webView != null) webView.post(block) else block()
        }

        @JavascriptInterface
        fun onApprovalsUpdated(count: Int) {
            if (!isOnMuseHost()) return
            val safe = count.coerceIn(0, 99)
            val webView = cachedWebViews[accountId]
            val block: () -> Unit = { approvalsCallbacks[accountId]?.invoke(safe); Unit }
            if (webView != null) webView.post(block) else block()
        }

        @JavascriptInterface
        fun onScheduledTasksUpdated(tasksJson: String) {
            if (!isOnMuseHost()) return
            val list = runCatching {
                val arr = org.json.JSONArray(tasksJson)
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optString(i, "").trim().take(80)
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.getOrDefault(emptyList())
            val webView = cachedWebViews[accountId]
            val block: () -> Unit = { scheduledTasksCallbacks[accountId]?.invoke(list); Unit }
            if (webView != null) webView.post(block) else block()
        }
    }

    companion object {
        private const val MAX_WARM_WEBVIEWS = 3

        /**
         * Quota observer, injected ONLY on muse.ai pages.
         * - Never overrides window.fetch, never hooks Notification.
         * - Never reads chat/message text or document.body.innerText
         *   for messages. The only DOM read is the subscription
         *   payload (RSC) and counts of assistant-message elements
         *   (length only, no text).
         * - The fetchSubscriptionAction id is discovered dynamically
         *   from the page's own Next.js chunks. There is NO hardcoded
         *   fallback id: if discovery fails, sync fails visibly via
         *   onSyncFailed() instead of silently using a stale id.
         * - Session status: this build does NOT intercept the page's
         *   own fetches. The injected script makes one explicit,
         *   same-origin, credentialed GET to /api/session and forwards
         *   only vm_state / vm_name / 401-expired to the bridge.
         */
        private val QUOTA_OBSERVER_JS = """
            (function() {
              if (!location.hostname || location.hostname !== 'muse.ai') return;

              function parseSubscriptionObject(sub) {
                if (!sub || typeof sub !== 'object') return null;
                var usage = sub.usage || {};
                var weeklyPct = typeof usage.percentUsed === 'number' ? Math.round(usage.percentUsed) : null;
                var resetText = '';
                if (typeof sub.statusSubtitle === 'string' && sub.statusSubtitle.trim()) {
                  resetText = sub.statusSubtitle.replace(/^weekly\s+limit\s+resets?(?:\s+on)?\s+/i, '').trim();
                }
                var planName = '';
                if (typeof sub.usageRowLabel === 'string') planName = sub.usageRowLabel.trim();
                else if (sub.tier && typeof sub.tier.name === 'string') planName = sub.tier.name.trim();
                var addPct = null;
                var addLeft = '';
                if (typeof sub.topupRowValueLabel === 'string' && sub.topupRowValueLabel.trim()) {
                  var am = sub.topupRowValueLabel.match(/(\d{1,3})\s*%\s*used(?:\s*\(([^)]+)\))?/i);
                  if (am) { addPct = parseInt(am[1], 10); if (am[2]) addLeft = am[2].trim(); }
                  else addLeft = sub.topupRowValueLabel.trim();
                }
                if (addPct === null && typeof sub.topupTotal === 'number' && sub.topupTotal > 0 && typeof sub.topupBalance === 'number') {
                  addPct = Math.max(0, Math.min(100, Math.round((1 - (sub.topupBalance / sub.topupTotal)) * 100)));
                }
                var addPermanent = !!(sub.topupRowLabel && String(sub.topupRowLabel).trim());
                if (weeklyPct === null && addPct === null) return null;
                return { planName: planName, weeklyUsedPercent: weeklyPct, weeklyResetText: resetText, additionalUsedPercent: addPct, additionalLeftText: addLeft, additionalPermanent: addPermanent };
              }

              function parseRscText(text) {
                if (!text || text.indexOf('"subscription"') === -1) return null;
                var lines = text.split(/\r?\n/);
                for (var i = 0; i < lines.length; i++) {
                  var line = lines[i].trim();
                  var colonIdx = line.indexOf(':');
                  var jsonPart = colonIdx > 0 && colonIdx <= 4 ? line.slice(colonIdx + 1) : line;
                  if (jsonPart.charAt(0) !== '{') continue;
                  try {
                    var parsed = JSON.parse(jsonPart);
                    if (parsed && parsed.subscription) return parseSubscriptionObject(parsed.subscription);
                  } catch (e) {}
                }
                return null;
              }

              function emitQuota(parsed, isManual) {
                if (!parsed) return false;
                var key = JSON.stringify(parsed);
                if (isManual || window.__safeLastUsagePayload !== key) {
                  window.__safeLastUsagePayload = key;
                  if (window.SafeContainerBridge && window.SafeContainerBridge.onUsageParsed) {
                    window.SafeContainerBridge.onUsageParsed(key, !!isManual);
                  }
                }
                return true;
              }

              async function resolveSubscriptionActionId() {
                if (window.__safeSubActionId) return window.__safeSubActionId;
                var scripts = document.querySelectorAll('script[src*="/_next/static/"]');
                for (var i = 0; i < scripts.length; i++) {
                  var src = scripts[i].src;
                  if (!src) continue;
                  try {
                    var res = await fetch(src, { cache: 'force-cache' });
                    var txt = await res.text();
                    var m = txt.match(/["']([0-9a-f]{40,42})["'][^;\n]{0,120}"fetchSubscriptionAction"/);
                    if (m && m[1]) { window.__safeSubActionId = m[1]; return m[1]; }
                  } catch (e) {}
                }
                return null;
              }

              async function fetchQuotaDirect(isManual) {
                if (window.__safeQuotaFetching) return false;
                window.__safeQuotaFetching = true;
                try {
                  var actionId = await resolveSubscriptionActionId();
                  if (!actionId) return false;
                  var res = await fetch('/', {
                    method: 'POST',
                    credentials: 'include',
                    headers: { 'Accept': 'text/x-component', 'Content-Type': 'text/plain;charset=UTF-8', 'Next-Action': actionId },
                    body: JSON.stringify([{ includeAgreement: false }])
                  });
                  if (res && res.ok) {
                    var txt = await res.text();
                    var parsed = parseRscText(txt);
                    if (parsed) return emitQuota(parsed, isManual);
                  }
                } catch (e) {
                } finally { window.__safeQuotaFetching = false; }
                return false;
              }

              async function fetchSessionStatus() {
                try {
                  var res = await fetch('/api/session', { credentials: 'include' });
                  var expired = res.status === 401;
                  var vmState = '', vmName = '';
                  if (res.ok) {
                    var data = await res.json();
                    if (data) {
                      if (data.vm_state || data.status) vmState = String(data.vm_state || data.status);
                      if (data.vm_name) vmName = String(data.vm_name);
                    }
                  }
                  if (window.SafeContainerBridge && window.SafeContainerBridge.onSessionStatus) {
                    window.SafeContainerBridge.onSessionStatus(vmState, vmName, expired);
                  }
                } catch (e) {}
              }

              function countOnlySignals() {
                try {
                  var msgs = document.querySelectorAll('[aria-label*="Assistant message" i], [data-testid*="assistant-message" i]');
                  var count = msgs.length;
                  if (window.__safePageSettled && count > (window.__safeLastAssistantCount || 0)) {
                    window.__safeLastAssistantCount = count;
                    if (window.SafeContainerBridge && window.SafeContainerBridge.onIncomingMessage) {
                      window.SafeContainerBridge.onIncomingMessage();
                    }
                  } else if (!window.__safePageSettled) {
                    window.__safeLastAssistantCount = count;
                  }
                  var panel = document.querySelector('[data-testid="hatch-status-panel-sliding-surface"]');
                  if (panel) {
                    var text = panel.innerText || '';
                    var apprMatch = text.match(/Approvals?\s*\(?(\d+)\)?/i);
                    var apprCount = apprMatch ? parseInt(apprMatch[1], 10) : 0;
                    if (apprCount !== window.__safeLastApprovals && window.SafeContainerBridge && window.SafeContainerBridge.onApprovalsUpdated) {
                      window.__safeLastApprovals = apprCount;
                      window.SafeContainerBridge.onApprovalsUpdated(apprCount);
                    }
                    var tasks = [];
                    var headings = panel.querySelectorAll('h3');
                    for (var i = 0; i < headings.length; i++) {
                      var ht = (headings[i].textContent || '').trim();
                      if (/scheduled tasks?/i.test(ht)) {
                        var nextEl = headings[i].nextElementSibling;
                        if (nextEl) {
                          var items = nextEl.querySelectorAll('li, [role="listitem"], p');
                          for (var j = 0; j < items.length && tasks.length < 6; j++) {
                            var it = (items[j].textContent || '').trim();
                            if (it) tasks.push(it);
                          }
                        }
                      }
                    }
                    var tJson = JSON.stringify(tasks);
                    if (tJson !== window.__safeLastTasksJson && window.SafeContainerBridge && window.SafeContainerBridge.onScheduledTasksUpdated) {
                      window.__safeLastTasksJson = tJson;
                      window.SafeContainerBridge.onScheduledTasksUpdated(tJson);
                    }
                  }
                } catch (e) {}
              }

              window.__safeSyncUsageNow = async function(isManual) {
                var ok = await fetchQuotaDirect(isManual);
                if (!ok && isManual && window.SafeContainerBridge && window.SafeContainerBridge.onSyncFailed) {
                  window.SafeContainerBridge.onSyncFailed();
                }
                return ok;
              };

              if (!window.__safeObserversInstalled) {
                window.__safeObserversInstalled = true;
                window.__safePageSettled = false;
                window.__safeLastAssistantCount = 0;
                window.__safeLastApprovals = -1;
                window.__safeLastTasksJson = '';
                setTimeout(function() {
                  window.__safePageSettled = true;
                  var msgs = document.querySelectorAll('[aria-label*="Assistant message" i], [data-testid*="assistant-message" i]');
                  window.__safeLastAssistantCount = msgs.length;
                  fetchSessionStatus();
                }, 2500);
                var extTimer = null;
                var extObserver = new MutationObserver(function() {
                  if (extTimer) clearTimeout(extTimer);
                  extTimer = setTimeout(countOnlySignals, 600);
                });
                if (document.body) {
                  extObserver.observe(document.body, { childList: true, subtree: true, characterData: true });
                }
              }
            })();
        """.trimIndent()
    }
}
