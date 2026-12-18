package com.mca.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.Display
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import java.security.MessageDigest
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.mca.app.ui.AboutScreen
import com.mca.app.ui.AccountFilter
import com.mca.app.ui.AccountStats
import com.mca.app.ui.AccountStatus
import com.mca.app.ui.AccountSwitcherScreen
import com.mca.app.ui.AddAccountSheet
import com.mca.app.ui.ActivityScreen
import com.mca.app.ui.AppAccent
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.AppThemeStyle
import com.mca.app.ui.MainTextColor
import com.mca.app.ui.BannerTextFont
import com.mca.app.ui.CustomizeScreen
import com.mca.app.ui.CustomWallpaper
import com.mca.app.ui.DailyActivityPoint
import com.mca.app.ui.HelpScreen
import com.mca.app.ui.HomeLayout
import com.mca.app.ui.HomeTelemetry
import com.mca.app.ui.HomeWallpaper
import com.mca.app.ui.LanguageScreen
import com.mca.app.ui.LoadingScreen
import com.mca.app.ui.LocalAppStrings
import com.mca.app.ui.LocalCompact
import com.mca.app.ui.LockScreen
import com.mca.app.ui.MonitorPage
import com.mca.app.ui.MuseAccount
import com.mca.app.ui.MuseSafeTheme
import com.mca.app.ui.schemeBackground
import com.mca.app.ui.OfficeFigureStyle
import com.mca.app.ui.OfficeScreen
import com.mca.app.ui.MuseUsageQuota
import com.mca.app.ui.ProfileScreen
import com.mca.app.ui.RolePreset
import com.mca.app.ui.RolesEditorScreen
import com.mca.app.ui.Room
import com.mca.app.ui.RoomModeBanner
import com.mca.app.ui.RoomRelay
import com.mca.app.ui.RoomScreen
import com.mca.app.ui.ScheduleScreen
import com.mca.app.ui.Screen
import com.mca.app.ui.SessionsPage
import com.mca.app.ui.SettingsScreen
import com.mca.app.ui.StatsScreen
import com.mca.app.ui.SubScreenScaffold
import com.mca.app.ui.ThemeMode
import com.mca.app.ui.UiPrefs
import com.mca.app.ui.UiSettings
import com.mca.app.ui.UpdateState
import com.mca.app.ui.WallpaperStore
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
            Toast.makeText(this, currentStrings().toasts.toastExported.replace("{n}", accounts.size.toString()), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, currentStrings().toasts.toastExportFailed, Toast.LENGTH_SHORT).show()
        }
    }

    private val importAccountsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            // S3: batasi ukuran file impor (maks 1 MB) supaya file
            // raksasa tidak membuat aplikasi macet/kehabisan memori.
            // Audit fix: readBytes() memenuhi memori DULU baru ukuran
            // diperiksa — file raksasa sudah OOM sebelum penolakan.
            // Baca dengan batas: berhenti begitu melewati 1 MB.
            val bytes = contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                var overflow = false
                while (!overflow) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    if (total > MAX_IMPORT_BYTES) overflow = true
                    else out.write(buffer, 0, n)
                }
                if (overflow) null else out.toByteArray()
            } ?: return@registerForActivityResult
            if (bytes == null) {
                Toast.makeText(
                    this, currentStrings().toasts.toastImportTooBig, Toast.LENGTH_SHORT
                ).show()
                return@registerForActivityResult
            }
            importAccounts(bytes.toString(Charsets.UTF_8))
        }.onFailure {
            Toast.makeText(this, currentStrings().toasts.toastImportFailed, Toast.LENGTH_SHORT).show()
        }
    }

    // Wallpaper kustom v1.6.0 ala Musang: foto / GIF / video dari
    // perangkat. OpenDocument (image/* + video/*) — salinan file
    // dibuat di internal storage, jadi izin URI tidak diperlukan
    // setelahnya. Salin di IO (bisa 50 MB), lalu terapkan.
    private val wallpaperPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch(Dispatchers.IO) {
            val result = WallpaperStore.saveCustom(this@MainActivity, uri)
            withContext(Dispatchers.Main) {
                result.onSuccess { custom ->
                    applyUiSettings(
                        uiSettings.copy(
                            wallpaperPreset = HomeWallpaper.NONE,
                            customWallpaperKind = custom.kind,
                            customWallpaperFile = custom.fileName
                        )
                    )
                    Toast.makeText(
                        this@MainActivity,
                        currentStrings().toasts.toastWallpaperSaved,
                        Toast.LENGTH_SHORT
                    ).show()
                }.onFailure { error ->
                    val text = mediaFailureText(
                        error,
                        currentStrings().toasts.toastWallpaperTooBig,
                        currentStrings().toasts.toastWallpaperUnsupported
                    )
                    Toast.makeText(this@MainActivity, text, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // v1.6.1: foto profil banner, latar banner, dan avatar
    // anggota Kantor — tiga picker, satu jalur simpan (beda
    // prefix file saja, pola WallpaperStore yang sama).
    private var officeAvatarTargetId by mutableStateOf<String?>(null)

    /** Toast gagal simpan media: sebutkan alasan bila diketahui
     * (v1.6.2 — mis. ekstensi ".xyz" yang tidak dikenali). */
    private fun mediaFailureText(error: Throwable, tooBig: String, unsupported: String): String {
        val base = when (error) {
            is WallpaperStore.TooBig -> tooBig
            else -> unsupported
        }
        val reason = (error as? WallpaperStore.Unsupported)?.reason
        return if (reason != null) "$base ($reason)" else base
    }

    private fun savePickedMedia(
        uri: Uri,
        filePrefix: String,
        onSaved: (CustomWallpaper) -> Unit
    ) {
        lifecycleScope.launch(Dispatchers.IO) {
            val result = WallpaperStore.saveCustom(this@MainActivity, uri, filePrefix)
            withContext(Dispatchers.Main) {
                result.onSuccess { onSaved(it) }.onFailure { error ->
                    val text = mediaFailureText(
                        error,
                        currentStrings().toasts.toastMediaTooBig,
                        currentStrings().toasts.toastMediaUnsupported
                    )
                    Toast.makeText(this@MainActivity, text, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun showMediaSavedToast() {
        Toast.makeText(
            this,
            currentStrings().toasts.toastMediaSaved,
            Toast.LENGTH_SHORT
        ).show()
    }

    private val profilePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        savePickedMedia(uri, WallpaperStore.BANNER_PROFILE_PREFIX) { custom ->
            applyUiSettings(
                uiSettings.copy(profileKind = custom.kind, profileFile = custom.fileName)
            )
            showMediaSavedToast()
        }
    }

    private val bannerBgPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        savePickedMedia(uri, WallpaperStore.BANNER_BG_PREFIX) { custom ->
            applyUiSettings(
                uiSettings.copy(bannerBgKind = custom.kind, bannerBgFile = custom.fileName)
            )
            showMediaSavedToast()
        }
    }

    private val officeAvatarPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = officeAvatarTargetId ?: return@registerForActivityResult
        if (uri == null) return@registerForActivityResult
        savePickedMedia(uri, WallpaperStore.officeAvatarPrefix(targetId)) { custom ->
            applyUiSettings(
                uiSettings.copy(
                    officeAvatars = uiSettings.officeAvatars + (targetId to custom)
                )
            )
            showMediaSavedToast()
        }
    }

    // v1.5.3 (brief §5): screen-transition easing (kinetic amOut).
    private val amOut = CubicBezierEasing(0.42f, 0f, 0f, 1f)

    private var accounts by mutableStateOf<List<MuseAccount>>(emptyList())
    // Ruang (v1.5.0, Agent B): repository + relay + state layar.
    private lateinit var roomRepository: RoomRepository
    private lateinit var roomRelay: RoomRelay
    private var rooms by mutableStateOf<List<Room>>(emptyList())
    private var roles by mutableStateOf<List<RolePreset>>(emptyList())
    private var activeRoom by mutableStateOf<Room?>(null)
    private var showRooms by mutableStateOf(false)
    private var showRolesEditor by mutableStateOf(false)
    // v1.5.4 — Kantor: true bila Kantor dibuka dari layar Ruang
    // (tombol kembali pulang ke Ruang), false bila dari drawer
    // (tombol kembali pulang ke Beranda).
    private var officeFromRoom by mutableStateOf(false)
    // Navigasi layar v1.5.0 (Monitor/Sesi/Aktivitas/Statistik terpisah).
    private var currentScreen by mutableStateOf<Screen>(Screen.Home)
    private var accountStats by mutableStateOf<Map<String, AccountStats>>(emptyMap())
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
                currentStrings().toasts.toastSignatureMismatch,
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
                currentStrings().toasts.toastDebuggerDetected,
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }
        accountRepository = AccountRepository(this)
        // v1.5.8: one-time migration Midnight -> Terang. v1.5.7
        // only changed the DEFAULT, so a phone that already stored
        // "midnight" (the v1.5.6 default, saved implicitly whenever
        // any other setting changed — never an explicit choice)
        // stayed dark. On the first v1.5.8 start, mark the flag
        // set and move a stored "midnight" to Terang. Marking the
        // flag even when nothing is migrated is what keeps the
        // invariant: a Midnight picked explicitly in Kostumisasi
        // AFTER v1.5.8 is never touched again, because the flag is
        // already set by then (seed -> applyUiSettings -> restart
        // -> seed again keeps the explicit choice).
        val storedThemeStyleId = UiPrefs.getThemeStyle(this)
        val afterBrightMigration = if (!UiPrefs.isThemeBrightMigrated(this)) {
            UiPrefs.setThemeBrightMigrated(this, true)
            if (storedThemeStyleId == AppThemeStyle.MIDNIGHT.id) {
                UiPrefs.setThemeStyle(this, AppThemeStyle.TERANG.id)
                AppThemeStyle.TERANG
            } else {
                AppThemeStyle.fromId(storedThemeStyleId)
            }
        } else {
            AppThemeStyle.fromId(storedThemeStyleId)
        }
        // v1.7.0: migrasi satu kali Terang -> Lembut. Nilai "terang"
        // tersimpan implisit setiap pengaturan lain diubah pada v1.5.7+,
        // sehingga tidak bisa dibedakan dari pilihan sadar Terang
        // (trade-off yang sama seperti migrasi v1.5.8). Gaya lain
        // (Midnight/Grafit/Material You) adalah pilihan sadar dan tidak
        // disentuh; bendera ditandai sekali agar pilihan Terang sesudah
        // v1.7.0 tetap dipertahankan.
        val themeStyle = if (!UiPrefs.isThemeLembutMigrated(this)) {
            UiPrefs.setThemeLembutMigrated(this, true)
            if (afterBrightMigration == AppThemeStyle.TERANG) {
                UiPrefs.setThemeStyle(this, AppThemeStyle.LEMBUT.id)
                AppThemeStyle.LEMBUT
            } else {
                afterBrightMigration
            }
        } else {
            afterBrightMigration
        }
        val storedWallpaper = UiPrefs.getCustomWallpaper(this)
        val storedProfile = UiPrefs.getBannerProfile(this)
        val storedBannerBg = UiPrefs.getBannerBg(this)
        uiSettings = UiSettings(
            themeMode = ThemeMode.fromCode(accountRepository.getThemeMode()),
            language = AppLanguage.fromCode(accountRepository.getLanguageCode()),
            accent = AppAccent.fromId(accountRepository.getAppAccentId()),
            // v1.5.6: color style, same UiPrefs pattern as fontScale.
            // v1.5.8: the value above already went through the
            // one-time Midnight -> Terang migration.
            themeStyle = themeStyle,
            compact = accountRepository.isCompactDensity(),
            mascotAnimation = accountRepository.isMascotAnimationEnabled(),
            // v1.5.1 fix (Bug 3): seed the state from the pref so the
            // size the user picked last session applies at once.
            fontScale = UiPrefs.getFontScale(this),
            // v1.6.0 ala Musang: layout + wallpaper, pola yang sama.
            homeLayout = HomeLayout.fromId(UiPrefs.getHomeLayout(this)),
            wallpaperPreset = HomeWallpaper.fromId(UiPrefs.getWallpaperPreset(this)),
            customWallpaperKind = storedWallpaper?.kind,
            customWallpaperFile = storedWallpaper?.fileName,
            // v1.6.1: profil + latar banner, gaya/warna teks,
            // figur Kantor, foto per anggota — pola yang sama.
            profileKind = storedProfile?.kind,
            profileFile = storedProfile?.fileName,
            bannerBgKind = storedBannerBg?.kind,
            bannerBgFile = storedBannerBg?.fileName,
            textFont = BannerTextFont.fromId(UiPrefs.getTextFont(this)),
            mainTextColor = MainTextColor.fromId(UiPrefs.getMainTextColor(this)),
            officeFigureStyle = OfficeFigureStyle.fromId(UiPrefs.getOfficeFigure(this)),
            officeAvatars = UiPrefs.getOfficeAvatars(this),
            // v1.6.3: zoom foto profil + transparansi kartu beranda.
            profileZoom = UiPrefs.getProfileZoom(this),
            cardTransparency = UiPrefs.getCardTransparency(this)
        )
        enableHighRefreshRate()
        configureSystemBars()
        telemetryCollector = TelemetryCollector(this)
        accounts = accountRepository.loadAccounts()
        accountStats = buildAccountStats()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        // Ruang (v1.5.0, Agent B): repository + relay. Lambda kuota
        // dibaca saat relay membutuhkannya (state accounts terbaru).
        roomRepository = RoomRepository(this)
        roomRelay = RoomRelay(
            context = this,
            repository = roomRepository,
            quotaUsedPercent = { id ->
                accounts.firstOrNull { it.id == id }?.usageQuota?.weeklyUsedPercent
            },
            // Per-turn warm-up (v1.5.0 audit fix): the relay warms
            // each member's WebView right before its turn.
            warmAccount = ::warmAccountWebView
        )
        rooms = roomRepository.loadRooms()
        roles = roomRepository.loadRoles()
        // v1.5.0: pemeriksaan pembaruan otomatis, sekali per buka.
        // Data saver (#31): jangan cek otomatis saat bukan Wi-Fi.
        // (Tombol manual "Periksa pembaruan" di Pengaturan tidak
        // dibatasi — itu permintaan eksplisit user.)
        // Audit (v1.5.3, S16): paling cepat 24 jam sekali — cek di
        // setiap cold start adalah panggilan jaringan yang sia-sia.
        if (UiPrefs.isAutoUpdateCheck(this) &&
            UiPrefs.isUpdateCheckDue(this) &&
            (!UiPrefs.isDataSaver(this) || QuotaSync.isOnWifi(this))
        ) checkForUpdate()
        appLockEnabled = accountRepository.isAppLockEnabled()
        isUnlocked = !appLockEnabled
        MuseNotificationHelper.ensureChannels(this)
        requestNotificationPermissionIfNeeded()
        handleNotificationIntent(intent)
        handleOpenAccountIntent(intent)
        setContent {
            CompositionLocalProvider(
                LocalAppStrings provides appStringsFor(resolveLanguage()),
                LocalCompact provides uiSettings.compact
            ) {
                MuseSafeTheme(
                    themeMode = uiSettings.themeMode,
                    accent = uiSettings.accent,
                    themeStyle = uiSettings.themeStyle,
                    // v1.5.1 fix (Bug 3): pass the state value — the
                    // theme recomposes when it changes, so the size
                    // applies immediately instead of at cold start.
                    fontScale = uiSettings.fontScale
                ) {
                // v1.5.3: loading screen on cold start. A brief
                // brand moment only (250 ms) — the accounts are
                // already loaded synchronously in onCreate, so
                // nothing is waited on, and it always completes,
                // so the splash can never trap the user. The old
                // 900 ms delay was the real reason opening the app
                // felt slow (diagnosis: the 200-500 ms Monitor
                // figure is network latency, not app speed).
                var showLoading by rememberSaveable { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(250L)
                    showLoading = false
                }
                if (showLoading) {
                    LoadingScreen(mascotAnimation = uiSettings.mascotAnimation)
                    return@MuseSafeTheme
                }
                if (appLockEnabled && !isUnlocked) {
                    LockScreen(onUnlockRequest = { promptUnlock() })
                    return@MuseSafeTheme
                }
                val activeAccount = accounts.firstOrNull { it.id == activeAccountId }
                LaunchedEffect(
                    activeAccountId,
                    currentScreen,
                    uiSettings.themeStyle,
                    uiSettings.themeMode
                ) {
                    configureSystemBars()
                    if (activeAccountId == null) {
                        refreshTelemetry(probeNetwork = telemetry.museOnline == null, checkCookies = true)
                        // Layar selain beranda (Monitor/Sesi/Aktivitas/
                        // Statistik/Pengaturan/...) butuh telemetri yang
                        // segar. Audit (v1.5.3, S1): 15 s, bukan 5 s —
                        // loop ini juga menghitung ukuran direktori di
                        // setiap putaran.
                        while (activeAccountId == null &&
                            currentScreen != Screen.Home
                        ) {
                            delay(15000L)
                            refreshTelemetry(probeNetwork = false, checkCookies = false)
                        }
                    }
                }
                // Pintasan layar utama mengikuti daftar akun (Agent C).
                LaunchedEffect(accounts) {
                    ShortcutHelper.publishAccountShortcuts(this@MainActivity, accounts)
                }
                // Banner mode Ruang (v1.5.0, Agent B): terlihat hanya
                // saat sebuah ruang sedang berjalan. Column membungkus
                // semua layar supaya banner tidak menumpuk konten.
                // v1.5.9: paint the full-screen background from the
                // scheme. Nothing above painted it — this root Column
                // had no background, so the dark window background
                // showed through and Terang looked "still dark" even
                // though buttons, cards and text already followed
                // the light scheme. LoadingScreen/LockScreen paint
                // their own scheme backgrounds (they return early,
                // before this Column).
                Column(
                    modifier = Modifier.fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    RoomModeBanner(relay = roomRelay)
                    if (activeAccount == null) {
                        // Ruang (v1.5.0, Agent B): editor peran didahulukan
                        // (dibuka dari layar Ruang), lalu layar Ruang;
                        // Screen.Room juga menampilkan RoomScreen.
                        if (showRolesEditor) {
                            RolesEditorScreen(
                                roles = roles,
                                onAddRole = { role -> roles = roomRepository.addRole(role) },
                                onUpdateRole = { role -> roles = roomRepository.updateRole(role) },
                                onDeleteRole = { role -> roles = roomRepository.deleteRole(role.id) },
                                onMoveRole = { from, to -> roles = roomRepository.moveRole(from, to) },
                                onBack = { showRolesEditor = false }
                            )
                        } else if (showRooms || currentScreen is Screen.Room) {
                            val roomId = (currentScreen as? Screen.Room)?.roomId
                            val selectedRoom = activeRoom
                                ?: roomId?.let { id -> rooms.firstOrNull { it.id == id } }
                            RoomScreen(
                                rooms = rooms,
                                roles = roles,
                                accounts = accounts,
                                activeRoom = selectedRoom,
                                isRoomActive = roomRelay.isRoomActive.collectAsState().value,
                                needsAttention = roomRelay.needsAttention.collectAsState().value,
                                currentStage = roomRelay.currentStage.collectAsState().value,
                                quotaUsedByAccount = accounts.associate {
                                    it.id to it.usageQuota?.weeklyUsedPercent
                                },
                                onSelectRoom = { room ->
                                    activeRoom = room
                                    // v1.5.5: run-view back passes null. When we
                                    // arrived via Screen.Room (e.g. back from
                                    // Kantor), the branch above would re-select
                                    // the same room from currentScreen and the
                                    // back button would do nothing. Drop to the
                                    // room list instead, so there is always a
                                    // way out to the dashboard.
                                    if (room == null && currentScreen is Screen.Room) {
                                        currentScreen = Screen.Home
                                        showRooms = true
                                    }
                                },
                                onSaveRoom = { room -> rooms = roomRepository.upsertRoom(room) },
                                onDeleteRoom = { room ->
                                    rooms = roomRepository.deleteRoom(room.id)
                                    if (activeRoom?.id == room.id) activeRoom = null
                                },
                                onStartRoom = { room -> startRoom(room) },
                                onStopRoom = { roomRelay.stop() },
                                onApproveReview = { approved ->
                                    if (approved) roomRelay.approvePendingReview()
                                    else roomRelay.requestRevisionFromReview()
                                },
                                onOpenRolesEditor = { showRolesEditor = true },
                                onApplyRoleTemplate = { template ->
                                    roles = roomRepository.applyRoleTemplate(template)
                                    // v1.5.6: the template repair rewrites
                                    // stored rooms — refresh the list (and
                                    // the selected room) so Start never uses
                                    // stale members with dangling roleIds.
                                    onRoomEvent()
                                },
                                // v1.5.5: role-template instructions follow
                                // the resolved app language (ID or EN).
                                templateIndonesian = resolveLanguage() == AppLanguage.ID,
                                onOpenOffice = { room ->
                                    officeFromRoom = true
                                    activeRoom = room
                                    showRooms = false
                                    currentScreen = Screen.Office(room.id)
                                },
                                // v1.5.6 — Chat per role: same workspace
                                // open as the Office screen.
                                onOpenChat = { account -> openAccount(account) },
                                onBack = {
                                    showRooms = false
                                    activeRoom = null
                                    currentScreen = Screen.Home
                                }
                            )
                        } else {
                            // v1.5.3 (brief §5): screen transitions.
                            // Enter: fade 280 ms (delayed 180 ms, the
                            // drawer is ~65% closed by then) + slide
                            // 8dp up; exit: fade 150 ms. Back to Home
                            // slides the other way (8dp down).
                            AnimatedContent(
                                targetState = currentScreen,
                                transitionSpec = {
                                    val back = targetState == Screen.Home
                                    (fadeIn(
                                        tween(280, delayMillis = 180, easing = amOut)
                                    ) + slideInVertically(
                                        tween(280, delayMillis = 180, easing = amOut)
                                    ) { if (back) -24 else 24 }) togetherWith
                                        fadeOut(tween(150))
                                },
                                label = "screenTransition"
                            ) { screen ->
                                when (screen) {
                                    Screen.Home -> {
                                        AccountSwitcherScreen(
                                            accounts = accounts,
                                            selectedFilter = selectedFilter,
                                            mascotAnimation = uiSettings.mascotAnimation,
                                            onFilterSelected = { selectedFilter = it },
                                            onOpenAccount = { target -> openAccount(target) },
                                            onAddAccountClick = { showAddSheet = true },
                                            onResetSession = { target -> resetAccountSession(target) },
                                            onDeleteAccount = { target -> deleteAccount(target) },
                                            onSleepToggle = { target -> setAccountSleeping(target) },
                                            onRenameAccount = { target, name -> updateAccountLabel(target, name) },
                                            onNavigateToScreen = { currentScreen = it },
                                            onOpenRooms = { showRooms = true },
                                            onOpenOffice = {
                                                officeFromRoom = false
                                                showRooms = false
                                                currentScreen = Screen.Office(activeRoom?.id)
                                            },
                                            warmAccountIds = warmAccountIds,
                                            uiSettings = uiSettings,
                                            onUiSettingsChange = { applyUiSettings(it) },
                                            onPickProfile = {
                                                profilePickerLauncher.launch(
                                                    arrayOf("image/*", "video/*")
                                                )
                                            },
                                            appLockEnabled = appLockEnabled,
                                            onLockNow = { isUnlocked = false }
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
                                    }
                                    Screen.Profile -> SubScreenScaffold(
                                        title = currentStrings().settings.sectionProfile,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        ProfileScreen(
                                            accountsCount = accounts.size,
                                            onNavigateToScreen = { currentScreen = it }
                                        )
                                    }
                                    Screen.Customize -> SubScreenScaffold(
                                        title = currentStrings().settings.sectionCustomize,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        CustomizeScreen(
                                            uiSettings = uiSettings,
                                            onUiSettingsChange = { applyUiSettings(it) },
                                            onForceDarkChange = {
                                                webViewManager.applyForceDarkToAll(it)
                                            },
                                            onPickWallpaper = {
                                                wallpaperPickerLauncher.launch(
                                                    arrayOf("image/*", "video/*")
                                                )
                                            },
                                            onRemoveWallpaper = {
                                                applyUiSettings(
                                                    uiSettings.copy(
                                                        wallpaperPreset = HomeWallpaper.NONE,
                                                        customWallpaperKind = null,
                                                        customWallpaperFile = null
                                                    )
                                                )
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    currentStrings().toasts.toastWallpaperRemoved,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onPickProfile = {
                                                profilePickerLauncher.launch(
                                                    arrayOf("image/*", "video/*")
                                                )
                                            },
                                            onRemoveProfile = {
                                                applyUiSettings(
                                                    uiSettings.copy(
                                                        profileKind = null,
                                                        profileFile = null
                                                    )
                                                )
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    currentStrings().toasts.toastMediaRemoved,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onPickBannerBg = {
                                                bannerBgPickerLauncher.launch(
                                                    arrayOf("image/*", "video/*")
                                                )
                                            },
                                            onRemoveBannerBg = {
                                                applyUiSettings(
                                                    uiSettings.copy(
                                                        bannerBgKind = null,
                                                        bannerBgFile = null
                                                    )
                                                )
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    currentStrings().toasts.toastMediaRemoved,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    }
                                    Screen.Language -> SubScreenScaffold(
                                        title = currentStrings().settings.sectionLanguage,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        LanguageScreen(
                                            uiSettings = uiSettings,
                                            onUiSettingsChange = { applyUiSettings(it) }
                                        )
                                    }
                                    Screen.Settings -> SubScreenScaffold(
                                        title = currentStrings().nav.tabSettings,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        SettingsScreen(
                                            appLockEnabled = appLockEnabled,
                                            onAppLockToggle = { enabled -> toggleAppLock(enabled) },
                                            onExportAccounts = {
                                                exportAccountsLauncher.launch("mcsafe-akun.json")
                                            },
                                            onImportAccounts = {
                                                importAccountsLauncher.launch(arrayOf("application/json"))
                                            },
                                            onWipeAllData = { wipeAllData() },
                                            onClearCache = { clearAppCache() },
                                            onMemoryBoost = { memoryBoost() },
                                            onSleepAll = { sleepAllAccounts() }
                                        )
                                    }
                                    Screen.About -> SubScreenScaffold(
                                        title = currentStrings().settings.sectionAbout,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        AboutScreen(
                                            updateState = updateState,
                                            onCheckUpdate = { checkForUpdate() },
                                            onOpenUrl = { openUrl(it) }
                                        )
                                    }
                                    Screen.Monitor -> SubScreenScaffold(
                                        title = currentStrings().workspace.monitorTitle,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        MonitorPage(
                                            telemetry = telemetry,
                                            accounts = accounts,
                                            onRefreshTelemetry = { refreshTelemetry(probeNetwork = true, checkCookies = true) }
                                        )
                                    }
                                    Screen.Sessions -> SubScreenScaffold(
                                        title = currentStrings().workspace.sessionsTitle,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        SessionsPage(
                                            accounts = accounts,
                                            warmAccountIds = warmAccountIds,
                                            cookieAccountIds = cookieAccountIds,
                                            onCloseWarmTab = { target -> closeWarmTab(target) },
                                            onCloseAllWarmTabs = { closeAllWarmTabs() }
                                        )
                                    }
                                    Screen.Activity -> SubScreenScaffold(
                                        title = currentStrings().misc.activityScreenTitle,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        ActivityScreen(dailyActivity = dailyActivity)
                                    }
                                    Screen.Stats -> SubScreenScaffold(
                                        title = currentStrings().workspace.statsTitle,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        StatsScreen(accounts = accounts, accountStats = accountStats)
                                    }
                                    // v1.6.0 — Jadwal Agentic ala Musang.
                                    Screen.Schedule -> SubScreenScaffold(
                                        title = currentStrings().workspace.scheduleTitle,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        ScheduleScreen(accounts = accounts)
                                    }
                                    Screen.Help -> SubScreenScaffold(
                                        title = currentStrings().misc.helpTitle,
                                        onBack = { currentScreen = Screen.Home }
                                    ) {
                                        HelpScreen()
                                    }
                                    is Screen.Office -> {
                                        // v1.5.4 — Kantor: the room is
                                        // the one named by the screen,
                                        // else the active room (drawer
                                        // entry), else null = pick one.
                                        val officeRoomId = screen.roomId
                                        val officeRoom = when {
                                            officeRoomId != null ->
                                                rooms.firstOrNull { it.id == officeRoomId }
                                            else -> activeRoom
                                        }
                                        OfficeScreen(
                                            room = officeRoom,
                                            rooms = rooms,
                                            roles = roles,
                                            accounts = accounts,
                                            isRoomActive = roomRelay.isRoomActive.collectAsState().value,
                                            needsAttention = roomRelay.needsAttention.collectAsState().value,
                                            currentStage = roomRelay.currentStage.collectAsState().value,
                                            currentTurnAccountId = roomRelay.currentTurnAccountId.collectAsState().value,
                                            quotaUsedByAccount = accounts.associate {
                                                it.id to it.usageQuota?.weeklyUsedPercent
                                            },
                                            mascotAnimation = uiSettings.mascotAnimation,
                                            figureStyle = uiSettings.officeFigureStyle,
                                            officeAvatars = uiSettings.officeAvatars,
                                            onFigureStyleSelected = { style ->
                                                applyUiSettings(
                                                    uiSettings.copy(officeFigureStyle = style)
                                                )
                                            },
                                            onPickOfficeAvatar = { accountId ->
                                                officeAvatarTargetId = accountId
                                                officeAvatarPickerLauncher.launch(
                                                    arrayOf("image/*", "video/*")
                                                )
                                            },
                                            onRemoveOfficeAvatar = { accountId ->
                                                applyUiSettings(
                                                    uiSettings.copy(
                                                        officeAvatars =
                                                            uiSettings.officeAvatars - accountId
                                                    )
                                                )
                                                Toast.makeText(
                                                    this@MainActivity,
                                                    currentStrings().toasts.toastMediaRemoved,
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            onSelectRoom = { selected ->
                                                activeRoom = selected
                                                currentScreen = Screen.Office(selected.id)
                                            },
                                            onOpenAccount = { target -> openAccount(target) },
                                            onOpenRooms = { showRooms = true },
                                            onApproveReview = { approved ->
                                                if (approved) roomRelay.approvePendingReview()
                                                else roomRelay.requestRevisionFromReview()
                                            },
                                            onBack = {
                                                if (officeFromRoom) {
                                                    currentScreen = Screen.Room(officeRoom?.id)
                                                } else {
                                                    currentScreen = Screen.Home
                                                }
                                            }
                                        )
                                    }
                                    is Screen.Room -> Unit // handled by the Room branch above
                                }
                            }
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
                                            currentStrings().toasts.toastLoginFirst,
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
                                    currentStrings().toasts.toastLoggedOut,
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onWebAction = { testId -> webViewManager.triggerWebAction(activeAccount.id, testId) }
                        )
                    }
                } // Column (RoomModeBanner + layar)
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // v1.5.0 (#23): terapkan pengaturan "Gelapkan halaman" ke
        // WebView yang sudah hangat — toggle di Pengaturan hanya
        // menulis UiPrefs, WebView lama tidak membacanya ulang.
        webViewManager.applyForceDarkToAll(UiPrefs.isForceDarkPage(this))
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
        val hadCustomWallpaper = uiSettings.customWallpaperFile != null
        val hadBannerProfile = uiSettings.profileFile != null
        val hadBannerBg = uiSettings.bannerBgFile != null
        val oldOfficeAvatars = uiSettings.officeAvatars
        uiSettings = next
        accountRepository.setThemeMode(next.themeMode.code)
        accountRepository.setLanguageCode(next.language.code)
        accountRepository.setAppAccentId(next.accent.id)
        // v1.5.6: persist the color style with the rest of the
        // settings so it survives a restart (UiPrefs owns the key).
        UiPrefs.setThemeStyle(this, next.themeStyle.id)
        accountRepository.setCompactDensity(next.compact)
        accountRepository.setMascotAnimationEnabled(next.mascotAnimation)
        // v1.5.1 fix (Bug 3): persist the size with the rest of the
        // settings so it survives a restart (UiPrefs owns the key).
        UiPrefs.setFontScale(this, next.fontScale)
        // v1.6.0 ala Musang: layout + wallpaper, pola yang sama.
        UiPrefs.setHomeLayout(this, next.homeLayout.id)
        UiPrefs.setWallpaperPreset(this, next.wallpaperPreset.id)
        UiPrefs.setCustomWallpaper(
            this,
            next.customWallpaperFile?.let {
                CustomWallpaper(next.customWallpaperKind ?: "image", it)
            }
        )
        // Kustom dicabut (ganti preset / hapus): file salinan ikut
        // dihapus supaya tidak jadi sampah di internal storage.
        if (hadCustomWallpaper && next.customWallpaperFile == null) {
            lifecycleScope.launch(Dispatchers.IO) {
                WallpaperStore.deleteCustom(this@MainActivity)
            }
        }
        // v1.6.1: profil + latar banner, gaya/warna teks, figur
        // Kantor, foto per anggota — pola yang sama.
        UiPrefs.setBannerProfile(
            this,
            next.profileFile?.let {
                CustomWallpaper(next.profileKind ?: "image", it)
            }
        )
        UiPrefs.setBannerBg(
            this,
            next.bannerBgFile?.let {
                CustomWallpaper(next.bannerBgKind ?: "image", it)
            }
        )
        UiPrefs.setTextFont(this, next.textFont.id)
        UiPrefs.setMainTextColor(this, next.mainTextColor.id)
        UiPrefs.setOfficeFigure(this, next.officeFigureStyle.id)
        UiPrefs.setOfficeAvatars(this, next.officeAvatars)
        // v1.6.3: zoom foto profil + transparansi kartu beranda.
        UiPrefs.setProfileZoom(this, next.profileZoom)
        UiPrefs.setCardTransparency(this, next.cardTransparency)
        if (hadBannerProfile && next.profileFile == null) {
            lifecycleScope.launch(Dispatchers.IO) {
                WallpaperStore.deleteCustom(
                    this@MainActivity, WallpaperStore.BANNER_PROFILE_PREFIX
                )
            }
        }
        if (hadBannerBg && next.bannerBgFile == null) {
            lifecycleScope.launch(Dispatchers.IO) {
                WallpaperStore.deleteCustom(
                    this@MainActivity, WallpaperStore.BANNER_BG_PREFIX
                )
            }
        }
        val removedAvatars = oldOfficeAvatars.keys - next.officeAvatars.keys
        if (removedAvatars.isNotEmpty()) {
            lifecycleScope.launch(Dispatchers.IO) {
                removedAvatars.forEach { id ->
                    WallpaperStore.deleteCustom(
                        this@MainActivity, WallpaperStore.officeAvatarPrefix(id)
                    )
                }
            }
        }
    }

    /** In-app update check: latest GitHub release vs this build. */
    private fun checkForUpdate() {
        if (updateState == UpdateState.Checking) return
        // Audit (v1.5.3, S16): record the check so the automatic
        // 24 h gate in onCreate can skip the next cold starts.
        UiPrefs.setLastUpdateCheckMs(this, System.currentTimeMillis())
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
                    Toast.makeText(this, currentStrings().toasts.toastLockStillOn, Toast.LENGTH_SHORT).show()
                    return@prompt
                }
                appLockEnabled = false
                isUnlocked = true
                accountRepository.setAppLockEnabled(false)
                Toast.makeText(this, currentStrings().toasts.toastLockOff, Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (!AppLockHelper.canAuthenticate(this)) {
            Toast.makeText(
                this,
                currentStrings().toasts.toastNoBiometric,
                Toast.LENGTH_LONG
            ).show()
            return
        }
        appLockEnabled = true
        isUnlocked = true
        accountRepository.setAppLockEnabled(true)
        Toast.makeText(this, currentStrings().toasts.toastLockOn, Toast.LENGTH_SHORT).show()
    }

    // ---- Impor akun (v1.0.8) ----
    // Label yang sudah ada dilewati; id profil selalu dibuat baru
    // supaya tidak bentrok dengan profil WebView yang sudah ada.
    private fun importAccounts(json: String) {
        val parsed = accountRepository.parseImportedAccounts(json)
        val existingLabels = accounts.map { it.label.trim().lowercase() }.toSet()
        val fresh = parsed.filterNot { (label, _) -> label.lowercase() in existingLabels }
        val created = fresh.map { (label, accentId) ->
            MuseAccount(
                id = accountRepository.newProfileId(),
                label = label,
                status = AccountStatus.NEW,
                accentId = accentId,
                lastOpenedText = currentStrings().accounts.neverOpened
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
                parsed.isEmpty() -> currentStrings().toasts.importEmpty
                created.isEmpty() -> currentStrings().toasts.importAllExist
                skipped > 0 -> currentStrings().toasts.importPartial
                    .replace("{n}", created.size.toString())
                    .replace("{m}", skipped.toString())
                else -> currentStrings().toasts.importDone
                    .replace("{n}", created.size.toString())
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
        // Audit fix: rooms + roles live in a separate prefs file and
        // survived "Erase all data". A wipe must wipe everything.
        roomRepository.clearAll()
        rooms = emptyList()
        roles = roomRepository.loadRoles()
        activeRoom = null
        showRooms = false
        showRolesEditor = false
        accounts = accountRepository.loadAccounts()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        cookieAccountIds = emptySet()
        warmAccountIds = emptySet()
        appLockEnabled = false
        isUnlocked = true
        currentScreen = Screen.Home
        refreshTelemetry(probeNetwork = false, checkCookies = true)
        Toast.makeText(this, currentStrings().toasts.toastAllDataDeleted, Toast.LENGTH_SHORT).show()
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

    // v1.5.9: whether the active color scheme is dark. Mirrors
    // MuseSafeTheme's effectiveDark (Theme.kt): the system night
    // flag resolves SYSTEM mode, and Terang is always light.
    private fun isSchemeDark(): Boolean {
        val systemDark = (resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val darkTheme = when (uiSettings.themeMode) {
            ThemeMode.SYSTEM -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        return darkTheme && uiSettings.themeStyle != AppThemeStyle.TERANG
    }

    // v1.5.9: system bars follow the active color scheme — both
    // bars take the scheme background, with dark icons on a light
    // scheme and light icons on a dark one. (The old code painted
    // the home status bar in the accent color and every other
    // screen navy, so the bars never matched a bright scheme.)
    @Suppress("DEPRECATION")
    private fun configureSystemBars() {
        val dark = isSchemeDark()
        val barColor = schemeBackground(uiSettings.themeStyle, dark).toArgb()
        window.statusBarColor = barColor
        window.navigationBarColor = barColor
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    private fun returnToHome() {
        flushActiveSessionDuration()
        webViewManager.flushAllCookies()
        webViewManager.pauseAllWebViews()
        activeAccountId = null
        currentScreen = Screen.Home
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
        // v1.5.0: akun yang sedang Sleep dibangunkan dulu — WebView-nya
        // dibuat ulang saat dibuka (kontrak Agent C: wakeAccount).
        if (account.sleeping) webViewManager.wakeAccount(account.id)
        val nowMs = System.currentTimeMillis()
        val updated = accounts.map { item ->
            if (item.id == account.id) {
                item.copy(
                    status = AccountStatus.ACTIVE,
                    sleeping = false,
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
        accountRepository.recordAccountOpen(account.id)
        accountStats = buildAccountStats()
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
        accountRepository.recordAccountOpen(newAccount.id)
        accountStats = buildAccountStats()
        dailyActivity = accountRepository.loadRecentDailyActivity()
        sessionStartElapsedMs = SystemClock.elapsedRealtime()
        activeAccountId = newAccount.id
    }

    // ---- Statistik & Sleep (v1.5.0) ----
    private fun buildAccountStats(): Map<String, AccountStats> =
        accounts.mapNotNull { account ->
            accountRepository.getAccountStats(account.id)?.let { account.id to it }
        }.toMap()

    /** Tidurkan / bangunkan akun dari grid beranda. */
    private fun setAccountSleeping(account: MuseAccount) {
        val sleeping = !account.sleeping
        if (sleeping) webViewManager.sleepAccount(account.id)
        else webViewManager.wakeAccount(account.id)
        accountRepository.setAccountSleeping(account.id, sleeping)
        accounts = accountRepository.loadAccounts()
        warmAccountIds = webViewManager.warmAccountIds
        Toast.makeText(
            this,
            if (sleeping) currentStrings().accounts.toastSlept else currentStrings().accounts.toastWoken,
            Toast.LENGTH_SHORT
        ).show()
    }

    // v1.5.3 (diagnosis Bug 2): the account note is gone — the
    // dialog now renames the account. Empty names are rejected;
    // a duplicate name falls back to the next suggested label.
    private fun updateAccountLabel(account: MuseAccount, name: String) {
        val trimmed = name.trim().take(40)
        if (trimmed.isEmpty()) return
        val finalLabel =
            if (accounts.any { it.id != account.id && it.label.trim().equals(trimmed, ignoreCase = true) }) {
                accountRepository.nextSuggestedLabel(accounts)
            } else trimmed
        updateAccountField(account.id) { it.copy(label = finalLabel) }
        Toast.makeText(this, currentStrings().toasts.toastRenamed, Toast.LENGTH_SHORT).show()
    }

    /** Tidurkan semua akun (Performa > Tidurkan Semua / Memory Boost). */
    private fun sleepAllAccounts() {
        webViewManager.sleepAllAccounts()
        val updated = accounts.map { it.copy(sleeping = true) }
        accounts = updated
        accountRepository.saveAccounts(updated)
        warmAccountIds = webViewManager.warmAccountIds
        Toast.makeText(this, currentStrings().accounts.toastSlept, Toast.LENGTH_SHORT).show()
    }

    /** Bersihkan cache (Performa > Bersihkan Cache). */
    private fun clearAppCache() {
        webViewManager.clearCache()
        Toast.makeText(this, currentStrings().settings.toastCacheCleared, Toast.LENGTH_SHORT).show()
    }

    /** Memory Boost: bersihkan cache + tidurkan semua akun. */
    private fun memoryBoost() {
        webViewManager.clearCache()
        webViewManager.sleepAllAccounts()
        val updated = accounts.map { it.copy(sleeping = true) }
        accounts = updated
        accountRepository.saveAccounts(updated)
        warmAccountIds = webViewManager.warmAccountIds
        Toast.makeText(this, currentStrings().settings.toastMemoryBoosted, Toast.LENGTH_SHORT).show()
    }

    // ---- Ruang (v1.5.0, Agent B) ----
    /**
     * Setiap RoomEvent: segarkan daftar ruang (+ ruang aktif) dari
     * repository. Segarkan selalu, supaya timeline/log/status ruang
     * aktif ikut mutakhir. Audit (v1.5.3, R14): the event payload
     * was never read — the callback takes no parameter now.
     */
    private fun onRoomEvent() {
        rooms = roomRepository.loadRooms()
        activeRoom = activeRoom?.let { current ->
            rooms.firstOrNull { it.id == current.id }
        }
    }

    /**
     * Warm (or return) one account's WebView. Used by the relay
     * right before each member's turn (per-turn warm-up, v1.5.0
     * audit fix) and by startRoom for the initial pre-warm.
     *
     * Audit fix: the warm-up used to pass onShowFileChooser =
     * { _, _ -> false }, and WebChromeClient is created ONCE per
     * WebView — so warming a cold account permanently disabled its
     * file chooser until the WebView was destroyed. The real file
     * chooser launcher is passed now.
     */
    private fun warmAccountWebView(accountId: String): WebView? {
        val account = accounts.firstOrNull { it.id == accountId } ?: return null
        return runCatching {
            webViewManager.getOrCreateWebView(
                context = this,
                account = account,
                onProgressChanged = {},
                onUsageCaptured = { captured, isManual ->
                    handleUsageCaptured(account.id, captured, showToast = isManual)
                },
                onUsageSyncFailed = {},
                onRendererGone = {},
                onShowFileChooser = ::launchFileChooser
            ).also { webViewManager.resumeActiveWebView(accountId) }
        }.getOrNull()
    }

    /**
     * Mulai sebuah ruang: hangatkan dulu WebView tiap anggota, lalu
     * jalankan relay.
     *
     * SafeWebViewManager hanya menahan MAX_WARM_WEBVIEWS = 3
     * WebView hangat — ruang dengan anggota lebih dari 3 kehilangan
     * WebView anggota yang dihangatkan duluan (LRU evict). Karena
     * itu relay menghangatkan ulang tiap anggota TEPAT SEBELUM
     * gilirannya (warmAccount di atas); peta yang dibangun di sini
     * hanya berisi yang masih hangat dan dipakai sebagai fallback.
     * Relay menghentikan run dengan pesan yang jelas bila WebView
     * anggota tidak ada (bukan diam-diam).
     */
    private fun startRoom(room: Room) {
        room.members.forEach { member ->
            val account = accounts.firstOrNull { it.id == member.accountId } ?: return@forEach
            // A sleeping member wakes for the room — clear the flag so
            // the home grid stops showing it as asleep while warm.
            if (account.sleeping) {
                updateAccountField(account.id) { it.copy(sleeping = false) }
            }
            warmAccountWebView(member.accountId)
        }
        val webViews = room.members.mapNotNull { member ->
            webViewManager.getCachedWebView(member.accountId)
                ?.let { member.accountId to it }
        }.toMap()
        roomRelay.startRoom(room, roles, webViews) { onRoomEvent() }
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
                item.copy(status = AccountStatus.NEW, lastOpenedText = currentStrings().lock.sessionResetLabel, usageQuota = null)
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
        // v1.5.0 (Agent C): catat kuota untuk pengingat reset mingguan.
        QuotaSync.onQuotaCaptured(this, accountId, normalized.weeklyUsedPercent)
        // Peringatan kuota menipis (v1.0.8): bila terpakai >= 80%.
        checkLowQuota(accountId, target.label, normalized.weeklyUsedPercent, "weekly", "Weekly")
        checkLowQuota(accountId, target.label, normalized.additionalUsedPercent, "additional", "Additional")
        if (showToast) {
            val parts = buildList {
                normalized.weeklyUsedPercent?.let { add("${currentStrings().accounts.quotaWeekly} $it%") }
                normalized.additionalUsedPercent?.let { add("${currentStrings().accounts.quotaAdditional} $it%") }
            }.joinToString(" • ")
            Toast.makeText(
                this,
                currentStrings().toasts.toastQuotaSaved.replace("{n}", target.label) +
                    (if (parts.isNotEmpty()) ": $parts" else ""),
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
        // Audit fix: drop the deleted account from every room, so the
        // relay does not fail loudly on a member that no longer exists.
        rooms = roomRepository.removeAccountFromRooms(account.id)
        activeRoom = activeRoom?.let { current ->
            rooms.firstOrNull { it.id == current.id }
        }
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
        handleOpenAccountIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        // Audit fix: shortcut intents carry BOTH extras (see
        // ShortcutHelper). Without this guard the account would be
        // opened twice — openCount, daily opens and session time all
        // counted double. The shortcut handler below owns those.
        if (intent?.hasExtra(ShortcutHelper.EXTRA_OPEN_ACCOUNT_ID) == true) return
        val targetAccountId = intent?.getStringExtra(MuseNotificationHelper.EXTRA_ACCOUNT_ID) ?: return
        val target = accounts.firstOrNull { it.id == targetAccountId } ?: return
        openAccount(target)
    }

    // v1.5.0 (Agent C): pintasan akun mengirim intent dengan extra
    // "open_account_id" — buka akun itu langsung.
    private fun handleOpenAccountIntent(intent: Intent?) {
        val targetAccountId = intent?.getStringExtra("open_account_id") ?: return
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
        // Audit (v1.5.3, S15): stop the relay scope — its jobs
        // (status ticker, timeout watchers) would otherwise live
        // past the Activity. Guarded: onCreate can return early
        // (signature/debugger check) before roomRelay exists.
        if (::roomRelay.isInitialized) roomRelay.cancel()
        super.onDestroy()
    }
}
