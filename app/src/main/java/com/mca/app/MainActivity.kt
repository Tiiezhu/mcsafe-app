package com.mca.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.widget.Toast
import java.security.MessageDigest
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.mca.app.ui.AccountFilter
import com.mca.app.ui.AccountStatus
import com.mca.app.ui.AccountSwitcherScreen
import com.mca.app.ui.AddAccountSheet
import com.mca.app.ui.AppAccent
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.DailyActivityPoint
import com.mca.app.ui.HomeTab
import com.mca.app.ui.HomeTelemetry
import com.mca.app.ui.LocalAppStrings
import com.mca.app.ui.LocalCompact
import com.mca.app.ui.LockScreen
import com.mca.app.ui.MuseAccount
import com.mca.app.ui.MuseSafeTheme
import com.mca.app.ui.MuseUsageQuota
import com.mca.app.ui.ThemeMode
import com.mca.app.ui.UiSettings
import com.mca.app.ui.UpdateState
import com.mca.app.ui.WebViewWorkspaceScreen
import com.mca.app.ui.appStringsFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : FragmentActivity() {
    // FragmentActivity (bukan ComponentActivity) karena BiometricPrompt
    // kunci aplikasi hanya menerima FragmentActivity. Semua API
    // ComponentActivity (setContent, registerForActivityResult)
    // tetap tersedia karena FragmentActivity adalah turunannya.
    private lateinit var accountRepository: AccountRepository
    private lateinit var telemetryCollector: TelemetryCollector
    private val webViewManager = SafeWebViewManager()

    private var pendingFileCallback: ValueCallback<Array<Uri>>? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = pendingFileCallback
        pendingFileCallback = null
        if (callback == null) return@registerForActivityResult
        callback.onReceiveValue(parseFileChooserResult(result.resultCode, result.data))
    }

    // Ekspor / impor daftar akun (v1.0.8). SAF: tanpa izin storage.
    private val exportAccountsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(accountRepository.exportAccountsJson(accounts).toByteArray())
            }
            Toast.makeText(this, currentStrings().toastExported.replace("{n}", accounts.size.toString()), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, currentStrings().toastExportFailed, Toast.LENGTH_SHORT).show()
        }
    }

    private val importAccountsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            // S3: batasi ukuran file impor (maks 1 MB) supaya file
            // raksasa tidak membuat aplikasi macet/kehabisan memori.
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@registerForActivityResult
            if (bytes.size > MAX_IMPORT_BYTES) {
                Toast.makeText(
                    this, currentStrings().toastImportTooBig, Toast.LENGTH_SHORT
                ).show()
                return@registerForActivityResult
            }
            importAccounts(bytes.toString(Charsets.UTF_8))
        }.onFailure {
            Toast.makeText(this, currentStrings().toastImportFailed, Toast.LENGTH_SHORT).show()
        }
    }

    private var accounts by mutableStateOf<List<MuseAccount>>(emptyList())
    private var selectedHomeTab by mutableStateOf(HomeTab.ACCOUNTS)
    private var selectedFilter by mutableStateOf(AccountFilter.ALL)
    private var activeAccountId by mutableStateOf<String?>(null)
    private var showAddSheet by mutableStateOf(false)
    private var telemetry by mutableStateOf(HomeTelemetry())
    private var dailyActivity by mutableStateOf<List<DailyActivityPoint>>(emptyList())
    private var cookieAccountIds by mutableStateOf<Set<String>>(emptySet())
    private var warmAccountIds by mutableStateOf<Set<String>>(emptySet())
    private var currentPageUrl by mutableStateOf("")
    private var webViewRenderEpoch by mutableIntStateOf(0)
    private var sessionStartElapsedMs: Long = 0L

    // Pengaturan (v1.4.0): tema, bahasa, aksen, kepadatan, animasi maskot.
    private var uiSettings by mutableStateOf(UiSettings())
    private var securityStatus by mutableStateOf(SecurityStatus())
    private var updateState by mutableStateOf<UpdateState>(UpdateState.Idle)

    // Kunci aplikasi (v1.0.8). isUnlocked=false saat cold start bila
    // kunci aktif; dikunci lagi bila aplikasi dijeda lebih dari
    // LOCK_GRACE_MS (file chooser yang sebentar tidak mengunci ulang).
    private var appLockEnabled by mutableStateOf(false)
    private var isUnlocked by mutableStateOf(true)
    private var pausedAtMs: Long = 0L

    companion object {
        private const val LOCK_GRACE_MS = 30_000L
        // Sidik jari SHA-256 sertifikat keystore rilis (S2). Ini BUKAN
        // rahasia — sidik jari sertifikat itu publik. Debug build
        // dilewati (BuildConfig.DEBUG) karena memakai debug keystore.
        private const val EXPECTED_RELEASE_CERT_SHA256 =
            "9D:8F:EA:93:07:E6:C3:CE:3C:8B:C4:AA:B6:02:A7:6F:17:43:BA:E4:F1:51:4F:7A:53:B2:58:D9:44:69:C0:BC"
        private const val MAX_IMPORT_BYTES = 1_048_576
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Anti-repackaging (S2, v1.2.1): build rilis harus ditandatangani
        // keystore resmi. Bila tidak cocok, beri peringatan dan keluar.
        // Jujur saja: cek di source publik mudah di-patch penyerang
        // serius, jadi ini hanya menghentikan repackaging kasual;
        // mitigasi nyata adalah distribusi (build sendiri dari source).
        if (!verifyReleaseSignature()) {
            Toast.makeText(
                this,
                "App signature mismatch — this is not the official MCSafe App.",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }
        // Anti-debug (v1.4.0): debugger yang menempel pada build rilis
        // bukan pemakaian normal. Build debug dikecualikan.
        if (!BuildConfig.DEBUG && SecurityChecks.isDebuggerAttached()) {
            Toast.makeText(
                this,
                "Debugger detected — the app cannot run while being debugged.",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }
        accountRepository = AccountRepository(this)
        uiSettings = UiSettings(
            themeMode = ThemeMode.fromCode(accountRepository.getThemeMode()),
            language = AppLanguage.fromCode(accountRepository.getLanguageCode()),
            accent = AppAccent.fromId(accountRepository.getAppAccentId()),
            compact = accountRepository.isCompactDensity(),
            mascotAnimation = accountRepository.isMascotAnimationEnabled()
        )
        securityStatus = SecurityChecks.collect()
        enableHighRefreshRate()
        configureSystemBars(isHome = true)
        telemetryCollector = TelemetryCollector(this)
        accounts = accountRepository.loadAccounts()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        appLockEnabled = accountRepository.isAppLockEnabled()
        isUnlocked = !appLockEnabled
        MuseNotificationHelper.ensureChannels(this)
        requestNotificationPermissionIfNeeded()
        handleNotificationIntent(intent)
        if (!webViewManager.isMultiProfileSupported) {
            Toast.makeText(
                this,
                currentStrings().toastMultiProfileUnsupported,
                Toast.LENGTH_LONG
            ).show()
        }
        setContent {
            CompositionLocalProvider(
                LocalAppStrings provides appStringsFor(resolveLanguage()),
                LocalCompact provides uiSettings.compact
            ) {
                MuseSafeTheme(themeMode = uiSettings.themeMode, accent = uiSettings.accent) {
                if (appLockEnabled && !isUnlocked) {
                    LockScreen(onUnlockRequest = { promptUnlock() })
                    return@MuseSafeTheme
                }
                val activeAccount = accounts.firstOrNull { it.id == activeAccountId }
                LaunchedEffect(activeAccountId, selectedHomeTab) {
                    configureSystemBars(isHome = activeAccountId == null)
                    if (activeAccountId == null) {
                        refreshTelemetry(probeNetwork = telemetry.museOnline == null, checkCookies = true)
                        if (selectedHomeTab != HomeTab.ACCOUNTS) {
                            while (activeAccountId == null && selectedHomeTab != HomeTab.ACCOUNTS) {
                                delay(5000L)
                                refreshTelemetry(probeNetwork = false, checkCookies = false)
                            }
                        }
                    }
                }
                if (activeAccount == null) {
                    AccountSwitcherScreen(
                        accounts = accounts,
                        selectedHomeTab = selectedHomeTab,
                        selectedFilter = selectedFilter,
                        telemetry = telemetry,
                        dailyActivity = dailyActivity,
                        warmAccountIds = warmAccountIds,
                        cookieAccountIds = cookieAccountIds,
                        uiSettings = uiSettings,
                        onUiSettingsChange = { applyUiSettings(it) },
                        securityStatus = securityStatus,
                        updateState = updateState,
                        onCheckUpdate = { checkForUpdate() },
                        onOpenUrl = { openUrl(it) },
                        onHomeTabSelected = { selectedHomeTab = it },
                        onFilterSelected = { selectedFilter = it },
                        onRefreshTelemetry = { refreshTelemetry(probeNetwork = true, checkCookies = true) },
                        onOpenAccount = { target -> openAccount(target) },
                        onAddAccountClick = {
                            // H1: mode satu akun bila WebView tidak mendukung
                            // multi-profile — akun ke-2 akan berbagi cookie
                            // dengan akun pertama (sesi ketukar).
                            if (!webViewManager.isMultiProfileSupported && accounts.isNotEmpty()) {
                                Toast.makeText(
                                    this,
                                    currentStrings().toastSingleAccountOnly,
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                showAddSheet = true
                            }
                        },
                        onRenameAccount = { target, newLabel -> renameAccount(target, newLabel) },
                        onResetSession = { target -> resetAccountSession(target) },
                        onDeleteAccount = { target -> deleteAccount(target) },
                        onCloseWarmTab = { target -> closeWarmTab(target) },
                        onCloseAllWarmTabs = { closeAllWarmTabs() },
                        appLockEnabled = appLockEnabled,
                        onAppLockToggle = { enabled -> toggleAppLock(enabled) },
                        onExportAccounts = {
                            exportAccountsLauncher.launch("mcsafe-akun.json")
                        },
                        onImportAccounts = {
                            importAccountsLauncher.launch(arrayOf("application/json"))
                        },
                        onWipeAllData = { wipeAllData() }
                    )
                    if (showAddSheet) {
                        AddAccountSheet(
                            suggestedLabel = accountRepository.nextSuggestedLabel(accounts),
                            onDismiss = { showAddSheet = false },
                            onCreateAndOpen = { label, accentId ->
                                showAddSheet = false
                                createAndOpenAccount(label, accentId)
                            }
                        )
                    }
                } else {
                    WebViewWorkspaceScreen(
                        activeAccount = activeAccount,
                        allAccounts = accounts,
                        pageUrl = currentPageUrl,
                        renderEpoch = webViewRenderEpoch,
                        webViewFactory = { context, account, onProgressChanged ->
                            webViewManager.setAccountEventCallbacks(
                                accountId = account.id,
                                onSessionStatus = { vmState, vmName, expired ->
                                    updateAccountField(account.id) {
                                        it.copy(
                                            vmState = vmState ?: it.vmState,
                                            vmName = vmName ?: it.vmName,
                                            sessionExpired = expired
                                        )
                                    }
                                },
                                onIncomingMessage = {
                                    // Generic signal only — no content.
                                    if (activeAccountId != account.id) {
                                        updateAccountField(account.id) {
                                            it.copy(unreadCount = it.unreadCount + 1)
                                        }
                                        val label = accounts.firstOrNull { it.id == account.id }?.label
                                            ?: account.label
                                        MuseNotificationHelper.showIncomingMessage(
                                            this@MainActivity, account.id, label
                                        )
                                    }
                                },
                                onApprovalsUpdated = { count ->
                                    updateAccountField(account.id) { it.copy(pendingApprovalsCount = count) }
                                },
                                onScheduledTasksUpdated = { tasks ->
                                    updateAccountField(account.id) { it.copy(scheduledTasks = tasks) }
                                },
                                onPageUrl = { url -> currentPageUrl = url }
                            )
                            webViewManager.getOrCreateWebView(
                                context = context,
                                account = account,
                                onProgressChanged = onProgressChanged,
                                onUsageCaptured = { captured, isManual ->
                                    handleUsageCaptured(account.id, captured, showToast = isManual)
                                },
                                onUsageSyncFailed = {
                                    Toast.makeText(
                                        this@MainActivity,
                                        "Pastikan akun sudah login di muse.ai untuk sync kuota.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                onRendererGone = {
                                    warmAccountIds = webViewManager.warmAccountIds
                                    if (activeAccountId == account.id) webViewRenderEpoch++
                                },
                                onShowFileChooser = ::launchFileChooser
                            ).also {
                                warmAccountIds = webViewManager.warmAccountIds
                                currentPageUrl = it.url ?: ""
                            }
                        },
                        onBackToAccounts = { returnToHome() },
                        onSwitchAccount = { nextAccount -> openAccount(nextAccount) },
                        onSyncUsage = { webView -> webViewManager.scanUsageNow(webView) },
                        onBackToMuse = { webView ->
                            webView.loadUrl(MuseAccount.MUSE_BASE_URL)
                        },
                        onLogout = {
                            webViewManager.logoutAccount(activeAccount.id)
                            updateAccountField(activeAccount.id) {
                                it.copy(usageQuota = null, sessionExpired = false)
                            }
                            Toast.makeText(
                                this@MainActivity,
                                currentStrings().toastLoggedOut,
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        onWebAction = { testId -> webViewManager.triggerWebAction(activeAccount.id, testId) }
                    )
                }
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Kunci lagi bila dijeda lebih lama dari masa tenggang.
        if (appLockEnabled && pausedAtMs > 0L &&
            SystemClock.elapsedRealtime() - pausedAtMs > LOCK_GRACE_MS
        ) {
            isUnlocked = false
        }
        pausedAtMs = 0L
        val currentId = activeAccountId
        if (currentId != null) {
            if (sessionStartElapsedMs == 0L) sessionStartElapsedMs = SystemClock.elapsedRealtime()
            webViewManager.resumeActiveWebView(currentId)
        } else {
            refreshTelemetry(probeNetwork = false, checkCookies = true)
        }
    }

    override fun onPause() {
        pausedAtMs = SystemClock.elapsedRealtime()
        flushActiveSessionDuration()
        webViewManager.flushAllCookies()
        webViewManager.pauseAllWebViews()
        super.onPause()
    }

    // ---- Pengaturan (v1.4.0) ----
    private fun resolveLanguage(): AppLanguage = when (val lang = uiSettings.language) {
        AppLanguage.AUTO ->
            AppLanguage.fromDeviceLocale(Locale.getDefault().toLanguageTag())
                ?: AppLanguage.ID
        else -> lang
    }

    private fun currentStrings() = appStringsFor(resolveLanguage())

    private fun applyUiSettings(next: UiSettings) {
        uiSettings = next
        accountRepository.setThemeMode(next.themeMode.code)
        accountRepository.setLanguageCode(next.language.code)
        accountRepository.setAppAccentId(next.accent.id)
        accountRepository.setCompactDensity(next.compact)
        accountRepository.setMascotAnimationEnabled(next.mascotAnimation)
    }

    /** In-app update check: latest GitHub release vs this build. */
    private fun checkForUpdate() {
        if (updateState == UpdateState.Checking) return
        updateState = UpdateState.Checking
        lifecycleScope.launch {
            updateState = withContext(Dispatchers.IO) {
                runCatching {
                    val url = URL("https://api.github.com/repos/Tiiezhu/mcsafe-app/releases/latest")
                    val conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 8000
                        readTimeout = 8000
                        setRequestProperty("Accept", "application/vnd.github+json")
                        setRequestProperty("User-Agent", "MCSafe-App")
                    }
                    try {
                        if (conn.responseCode != 200) return@runCatching UpdateState.Failed
                        val body = conn.inputStream.bufferedReader().readText()
                        val obj = JSONObject(body)
                        val tag = obj.optString("tag_name", "")
                        val htmlUrl = obj.optString(
                            "html_url",
                            "https://github.com/Tiiezhu/mcsafe-app/releases"
                        )
                        if (tag.isBlank()) UpdateState.Failed
                        else if (tag == "v" + BuildConfig.VERSION_NAME) UpdateState.Latest
                        else UpdateState.Available(tag, htmlUrl)
                    } finally {
                        conn.disconnect()
                    }
                }.getOrDefault(UpdateState.Failed)
            }
        }
    }

    private fun openUrl(url: String) {
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    // ---- Anti-repackaging (S2, v1.2.1) ----
    private fun verifyReleaseSignature(): Boolean {
        if (BuildConfig.DEBUG) return true
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageManager.getPackageInfo(
                    packageName, PackageManager.GET_SIGNING_CERTIFICATES
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)
            }
            val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            } ?: return false
            val digest = MessageDigest.getInstance("SHA-256")
            certs.any { cert ->
                digest.digest(cert.toByteArray())
                    .joinToString(":") { "%02X".format(it) } == EXPECTED_RELEASE_CERT_SHA256
            }
        }.getOrDefault(false)
    }

    // ---- Kunci aplikasi (v1.0.8) ----
    private fun promptUnlock() {
        AppLockHelper.prompt(this) { success ->
            if (success) isUnlocked = true
        }
    }

    private fun toggleAppLock(enabled: Boolean) {
        if (!enabled) {
            // S1: mematikan kunci WAJIB autentikasi dulu — kalau tidak,
            // siapa pun yang memegang HP yang sudah terbuka bisa
            // mematikannya dari tab Monitor.
            AppLockHelper.prompt(this) { success ->
                if (!success) {
                    Toast.makeText(this, "Kunci tetap aktif.", Toast.LENGTH_SHORT).show()
                    return@prompt
                }
                appLockEnabled = false
                isUnlocked = true
                accountRepository.setAppLockEnabled(false)
                Toast.makeText(this, "Kunci aplikasi nonaktif.", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (!AppLockHelper.canAuthenticate(this)) {
            Toast.makeText(
                this,
                "Perangkat ini belum punya sidik jari atau PIN — aktifkan dulu di Pengaturan HP.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        appLockEnabled = true
        isUnlocked = true
        accountRepository.setAppLockEnabled(true)
        Toast.makeText(this, "Kunci aplikasi aktif.", Toast.LENGTH_SHORT).show()
    }

    // ---- Impor akun (v1.0.8) ----
    // Label yang sudah ada dilewati; id profil selalu dibuat baru
    // supaya tidak bentrok dengan profil WebView yang sudah ada.
    private fun importAccounts(json: String) {
        val parsed = accountRepository.parseImportedAccounts(json)
        // H1: mode satu akun bila WebView tidak mendukung multi-profile.
        if (!webViewManager.isMultiProfileSupported && accounts.isNotEmpty() &&
            parsed.isNotEmpty()
        ) {
            Toast.makeText(
                this,
                "WebView perangkat ini tidak mendukung multi-profil — impor dibatalkan, hanya 1 akun yang bisa dipakai di sini.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        val existingLabels = accounts.map { it.label.trim().lowercase() }.toSet()
        val fresh = parsed.filterNot { (label, _) -> label.lowercase() in existingLabels }
        val created = fresh.map { (label, accentId) ->
            MuseAccount(
                id = accountRepository.newProfileId(),
                label = label,
                status = AccountStatus.NEW,
                accentId = accentId,
                lastOpenedText = "Belum dibuka"
            )
        }
        if (created.isNotEmpty()) {
            accounts = accounts + created
            accountRepository.saveAccounts(accounts)
        }
        val skipped = parsed.size - fresh.size
        Toast.makeText(
            this,
            when {
                parsed.isEmpty() -> "File impor tidak berisi akun yang valid."
                created.isEmpty() -> "Semua akun di file sudah ada."
                skipped > 0 -> "${created.size} akun diimpor, $skipped dilewati (sudah ada). Login ulang tiap akun impor."
                else -> "${created.size} akun diimpor. Login ulang tiap akun impor."
            },
            Toast.LENGTH_LONG
        ).show()
    }

    // ---- Hapus semua data (v1.0.8) ----
    private fun wipeAllData() {
        flushActiveSessionDuration()
        activeAccountId = null
        sessionStartElapsedMs = 0L
        webViewManager.destroyAll()
        accounts.forEach { webViewManager.resetOrDeleteProfile(it.id) }
        accountRepository.clearAll()
        accounts = accountRepository.loadAccounts()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        cookieAccountIds = emptySet()
        warmAccountIds = emptySet()
        appLockEnabled = false
        isUnlocked = true
        selectedHomeTab = HomeTab.ACCOUNTS
        refreshTelemetry(probeNetwork = false, checkCookies = true)
        Toast.makeText(this, "Semua data dihapus.", Toast.LENGTH_SHORT).show()
    }

    private fun refreshTelemetry(probeNetwork: Boolean, checkCookies: Boolean = true) {
        lifecycleScope.launch {
            warmAccountIds = webViewManager.warmAccountIds
            val detectedCookies = if (checkCookies) {
                webViewManager.accountsWithCookies(accounts.map { it.id }).also {
                    cookieAccountIds = it
                }
            } else cookieAccountIds
            if (checkCookies) dailyActivity = accountRepository.loadRecentDailyActivity()
            val snapshot = withContext(Dispatchers.IO) {
                telemetryCollector.collectLocalSnapshot(
                    multiProfileSupported = webViewManager.isMultiProfileSupported,
                    warmWebViewCount = webViewManager.warmCount,
                    cookieProfileCount = detectedCookies.size,
                    previous = telemetry
                )
            }
            telemetry = if (probeNetwork) snapshot.copy(isProbing = true) else snapshot
            if (probeNetwork) telemetry = telemetryCollector.probeMuseEndpoint(telemetry)
        }
    }

    @Suppress("DEPRECATION")
    private fun enableHighRefreshRate() {
        runCatching {
            val currentDisplay: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: windowManager.defaultDisplay
            } else {
                windowManager.defaultDisplay
            } ?: return
            val currentMode = currentDisplay.mode ?: return
            val bestMode = currentDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate } ?: return
            if (bestMode.modeId != currentMode.modeId) {
                window.attributes = window.attributes.apply {
                    preferredDisplayModeId = bestMode.modeId
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun configureSystemBars(isHome: Boolean) {
        if (isHome) {
            window.statusBarColor = uiSettings.accent.lightPrimary.toArgb()
            window.navigationBarColor = 0xFFDBEAFF.toInt()
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = true
            }
        } else {
            val navy = 0xFF0A1730.toInt()
            window.statusBarColor = navy
            window.navigationBarColor = navy
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    private fun returnToHome() {
        flushActiveSessionDuration()
        webViewManager.flushAllCookies()
        webViewManager.pauseAllWebViews()
        activeAccountId = null
        refreshTelemetry(probeNetwork = true, checkCookies = true)
    }

    private fun flushActiveSessionDuration() {
        val currentId = activeAccountId ?: return
        if (sessionStartElapsedMs <= 0L) return
        val elapsedSeconds = ((SystemClock.elapsedRealtime() - sessionStartElapsedMs) / 1000L)
            .coerceAtLeast(0L)
        sessionStartElapsedMs = 0L
        if (elapsedSeconds == 0L) return
        val updated = accounts.map { item ->
            if (item.id == currentId) item.copy(totalSessionSeconds = item.totalSessionSeconds + elapsedSeconds)
            else item
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
    }

    private fun openAccount(account: MuseAccount) {
        if (activeAccountId != null && activeAccountId != account.id) flushActiveSessionDuration()
        val nowMs = System.currentTimeMillis()
        val updated = accounts.map { item ->
            if (item.id == account.id) {
                item.copy(
                    status = AccountStatus.ACTIVE,
                    lastOpenedText = accountRepository.formatOpenedTimestamp(),
                    openCount = item.openCount + 1,
                    lastOpenedEpochMs = nowMs,
                    unreadCount = 0
                )
            } else item
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
        accountRepository.recordDailyOpen()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        activeAccountId = account.id
    }

    private fun createAndOpenAccount(label: String, accentId: String) {
        val nowMs = System.currentTimeMillis()
        val newAccount = MuseAccount(
            id = accountRepository.newProfileId(),
            label = label,
            status = AccountStatus.ACTIVE,
            accentId = accentId,
            lastOpenedText = accountRepository.formatOpenedTimestamp(),
            openCount = 1,
            lastOpenedEpochMs = nowMs
        )
        accounts = accounts + newAccount
        accountRepository.saveAccounts(accounts)
        accountRepository.recordDailyOpen()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        activeAccountId = newAccount.id
    }

    private fun renameAccount(account: MuseAccount, newLabel: String) {
        val updated = accounts.map { item ->
            if (item.id == account.id) item.copy(label = newLabel) else item
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
    }

    private fun resetAccountSession(account: MuseAccount) {
        if (activeAccountId == account.id) {
            flushActiveSessionDuration()
            activeAccountId = null
        }
        webViewManager.resetOrDeleteProfile(account.id)
        warmAccountIds = webViewManager.warmAccountIds
        val updated = accounts.map { item ->
            if (item.id == account.id) {
                item.copy(status = AccountStatus.NEW, lastOpenedText = "Sesi direset", usageQuota = null)
            } else item
        }
        accounts = updated
        accountRepository.saveAccounts(updated)
        refreshTelemetry(probeNetwork = false, checkCookies = true)
    }

    private fun handleUsageCaptured(
        accountId: String,
        captured: MuseUsageQuota,
        showToast: Boolean
    ) {
        val target = accounts.firstOrNull { it.id == accountId } ?: return
        val normalized = captured.copy(syncedAtText = accountRepository.formatSyncTimestamp())
        accounts = accounts.map { item ->
            if (item.id == accountId) item.copy(usageQuota = normalized) else item
        }
        accountRepository.saveAccounts(accounts)
        // Peringatan kuota menipis (v1.0.8): bila terpakai >= 80%.
        checkLowQuota(accountId, target.label, normalized.weeklyUsedPercent, "weekly", "Weekly")
        checkLowQuota(accountId, target.label, normalized.additionalUsedPercent, "additional", "Additional")
        if (showToast) {
            val parts = buildList {
                normalized.weeklyUsedPercent?.let { add("Weekly $it%") }
                normalized.additionalUsedPercent?.let { add("Extra $it%") }
            }.joinToString(" • ")
            Toast.makeText(
                this,
                "Kuota ${target.label} tersimpan${if (parts.isNotEmpty()) ": $parts" else ""}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Peringatan kuota menipis (v1.0.8). Notifikasi sekali per angka:
     * diingatkan lagi bila naik >= 5%, atau bila kuota ter-reset lalu
     * menipis lagi (angka turun di bawah catatan terakhir).
     */
    private fun checkLowQuota(
        accountId: String,
        accountLabel: String,
        usedPercent: Int?,
        kind: String,
        kindLabel: String
    ) {
        val used = usedPercent ?: return
        if (used < 80) return
        val lastWarned = accountRepository.lastQuotaWarnedPercent(accountId, kind)
        val shouldWarn = lastWarned == null || used < lastWarned || used >= lastWarned + 5
        if (!shouldWarn) return
        accountRepository.setQuotaWarnedPercent(accountId, kind, used)
        MuseNotificationHelper.showLowQuotaWarning(
            this, accountId, accountLabel, kindLabel, (100 - used).coerceAtLeast(0)
        )
    }

    private fun deleteAccount(account: MuseAccount) {
        if (activeAccountId == account.id) {
            sessionStartElapsedMs = 0L
            activeAccountId = null
        }
        webViewManager.resetOrDeleteProfile(account.id)
        warmAccountIds = webViewManager.warmAccountIds
        accounts = accounts.filterNot { it.id == account.id }
        accountRepository.saveAccounts(accounts)
        refreshTelemetry(probeNetwork = false, checkCookies = true)
    }

    private fun closeWarmTab(account: MuseAccount) {
        webViewManager.destroyWebView(account.id, clearCache = false)
        warmAccountIds = webViewManager.warmAccountIds
        refreshTelemetry(probeNetwork = false, checkCookies = false)
    }

    private fun closeAllWarmTabs() {
        webViewManager.destroyAll()
        warmAccountIds = webViewManager.warmAccountIds
        refreshTelemetry(probeNetwork = false, checkCookies = false)
    }

    private fun launchFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: WebChromeClient.FileChooserParams
    ): Boolean {
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = filePathCallback
        val intent = runCatching {
            fileChooserParams.createIntent().apply {
                if (fileChooserParams.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE) {
                    putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                }
            }
        }.getOrElse {
            pendingFileCallback = null
            filePathCallback.onReceiveValue(null)
            return false
        }
        return runCatching {
            fileChooserLauncher.launch(intent)
            true
        }.getOrElse {
            pendingFileCallback = null
            filePathCallback.onReceiveValue(null)
            false
        }
    }

    private fun parseFileChooserResult(resultCode: Int, data: Intent?): Array<Uri>? {
        if (resultCode != Activity.RESULT_OK || data == null) return null
        val clipData = data.clipData
        if (clipData != null && clipData.itemCount > 0) {
            return Array(clipData.itemCount) { index -> clipData.getItemAt(index).uri }
        }
        return WebChromeClient.FileChooserParams.parseResult(resultCode, data)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val targetAccountId = intent?.getStringExtra(MuseNotificationHelper.EXTRA_ACCOUNT_ID) ?: return
        val target = accounts.firstOrNull { it.id == targetAccountId } ?: return
        openAccount(target)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun updateAccountField(accountId: String, transform: (MuseAccount) -> MuseAccount) {
        accounts = accounts.map { if (it.id == accountId) transform(it) else it }
        accountRepository.saveAccounts(accounts)
    }

    override fun onDestroy() {
        flushActiveSessionDuration()
        pendingFileCallback?.onReceiveValue(null)
        pendingFileCallback = null
        webViewManager.destroyAll()
        super.onDestroy()
    }
}
