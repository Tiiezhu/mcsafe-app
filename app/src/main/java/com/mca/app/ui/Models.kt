package com.mca.app.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class AccountStatus(val label: String) {
    ACTIVE("Sesi Aktif"),
    NEW("Baru")
}

enum class AccountFilter(val label: String) {
    ALL("Semua"),
    ACTIVE("Aktif"),
    NEW("Baru")
}

enum class HomeTab(val label: String) {
    ACCOUNTS("Akun"),
    SETTINGS("Pengaturan")
}

/**
 * Navigasi tingkat atas (v1.5.0). Monitor / Sesi / Aktivitas /
 * Statistik adalah layar terpisah yang dibuka dari Pengaturan >
 * Profil, bukan tab beranda. Room menampilkan RoomScreen
 * (MainActivity, state showRooms) dan editor peran
 * (RolesEditorScreen, state showRolesEditor).
 */
sealed interface Screen {
    data object Home : Screen
    data object Monitor : Screen
    data object Sessions : Screen
    data object Activity : Screen
    data object Stats : Screen
    data object Settings : Screen
    data object Help : Screen
    data class Room(val roomId: String?) : Screen
}

/**
 * Settings sections (v1.5.2): the side menu opens Settings scrolled
 * to one of these. Order matches the LazyColumn items in
 * SettingsScreen (Profile 0 … About 5) — scrollToItem uses the
 * ordinal, so keep them in sync when reordering sections.
 */
enum class SettingsSection {
    PROFILE, APPEARANCE, LANGUAGE, CUSTOMIZE, DATA, ABOUT
}

/**
 * UI preferences (v1.4.0 Settings). One immutable snapshot passed
 * from MainActivity down to the home screens; a single
 * onUiSettingsChange callback writes it back to SharedPreferences.
 */
@Immutable
data class UiSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.AUTO,
    val accent: AppAccent = AppAccent.BLUE,
    val compact: Boolean = true,
    val mascotAnimation: Boolean = true,
    // v1.5.1 fix (Bug 3): fontScale must be Compose state, like
    // themeMode/accent — a pref read inside the theme never
    // recomposed when the user changed the size in Settings.
    val fontScale: Float = 1f
)

/** Result of the in-app update check (GitHub latest release). */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data class Available(val tag: String, val url: String) : UpdateState
    data object Failed : UpdateState
}

enum class AccentPreset(
    val id: String,
    val label: String,
    val color: Color
) {
    TEAL("mint", "Teal", Color(0xFF2A7566)),
    YELLOW("amber", "Yellow", Color(0xFFF6B531)),
    PINK("coral", "Pink", Color(0xFFF4768B)),
    LAVENDER("lavender", "Violet", Color(0xFF4F49C4)),
    ORANGE("emerald", "Orange", Color(0xFFF59A5B)),
    CYAN("cyan", "Sky", Color(0xFF0284C7));

    companion object {
        fun fromId(id: String): AccentPreset =
            entries.firstOrNull { it.id == id } ?: TEAL
    }
}

/**
 * Quota only: percentages and reset text. No chat content, no token,
 * no cookie, no message text is ever stored in this model.
 */
@Immutable
data class MuseUsageQuota(
    val planName: String = "",
    val weeklyUsedPercent: Int? = null,
    val weeklyResetText: String = "",
    val additionalUsedPercent: Int? = null,
    val additionalLeftText: String = "",
    val additionalPermanent: Boolean = false,
    val syncedAtEpochMs: Long = 0L,
    val syncedAtText: String = ""
)

@Immutable
data class MuseAccount(
    val id: String,
    val label: String,
    val status: AccountStatus = AccountStatus.NEW,
    val accentId: String = AccentPreset.TEAL.id,
    val lastOpenedText: String = "Belum dibuka",
    // Catatan bebas per akun (v1.5.0) + status Sleep (v1.5.0):
    // akun Sleep tidak memegang WebView hangat (hemat RAM).
    val note: String = "",
    val sleeping: Boolean = false,
    val targetUrl: String = MUSE_BASE_URL,
    val openCount: Int = 0,
    val totalSessionSeconds: Long = 0L,
    val lastOpenedEpochMs: Long = 0L,
    val usageQuota: MuseUsageQuota? = null,
    // Generic status only. detectedName in the original app read the
    // page title / identity element; this build does NOT do that.
    // vmState/vmName come only from /api/session status fields.
    val vmState: String? = null,
    val vmName: String? = null,
    val sessionExpired: Boolean = false,
    // Counts only — never message content.
    val unreadCount: Int = 0,
    val pendingApprovalsCount: Int = 0,
    // Scheduled-task titles only, never bodies/prompts.
    val scheduledTasks: List<String> = emptyList()
) {
    val accentColor: Color
        get() = AccentPreset.fromId(accentId).color

    val initials: String
        get() = label
            .trim()
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifEmpty { "M" }

    companion object {
        const val MUSE_BASE_URL = "https://muse.ai"
        const val MUSE_HOST = "muse.ai"
    }
}

@Immutable
data class DailyActivityPoint(
    val dayLabel: String,
    val count: Int
)

/** Statistik pemakaian per akun (v1.5.0): berapa kali dibuka + kapan terakhir. */
@Immutable
data class AccountStats(
    val opens: Int,
    val lastOpenedAt: Long
)

@Immutable
data class HomeTelemetry(
    val appHeapUsedMb: Int = 0,
    val appHeapMaxMb: Int = 1,
    val deviceRamUsedGb: Float = 0f,
    val deviceRamTotalGb: Float = 0f,
    val deviceRamPercent: Int = 0,
    val profileStorageBytes: Long = 0L,
    val deviceFreeGb: Float = 0f,
    val webViewVersion: String = "-",
    // v1.5.0: peringatan WebView usang (nilai dipetakan agen penggabung).
    val webViewStale: Boolean = false,
    val webViewLastUpdate: String = "-",
    val multiProfileSupported: Boolean = false,
    val warmWebViewCount: Int = 0,
    val cookieProfileCount: Int = 0,
    val museOnline: Boolean? = null,
    val museLatencyMs: Long? = null,
    val museHttpStatus: Int? = null,
    val isProbing: Boolean = false,
    val lastUpdatedText: String = "-"
)
