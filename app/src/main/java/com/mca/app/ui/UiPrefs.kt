package com.mca.app.ui

import android.content.Context

/**
 * Small v1.5.0 preferences (font size, data saver, force-dark page,
 * auto update check, auto quota sync). Stored in the SAME prefs file
 * as the accounts ("muse_multi_safe_accounts") — the file name must
 * never change, or the user's accounts are lost.
 */
object UiPrefs {
    private const val PREFS_NAME = "muse_multi_safe_accounts"
    private const val KEY_FONT_SCALE = "font_scale"
    private const val KEY_THEME_STYLE = "theme_style"
    private const val KEY_THEME_BRIGHT_MIGRATED = "theme_bright_migrated"
    private const val KEY_THEME_LEMBUT_MIGRATED = "theme_lembut_migrated"
    private const val KEY_DATA_SAVER = "data_saver"
    private const val KEY_FORCE_DARK_PAGE = "force_dark_page"
    private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
    private const val KEY_AUTO_QUOTA_SYNC = "auto_quota_sync"
    private const val KEY_LAST_UPDATE_CHECK = "last_update_check_ms"
    // v1.6.0 ala Musang: tata letak beranda + wallpaper. Satu
    // string "kind|fileName" untuk kustom (kosong = tidak ada).
    private const val KEY_HOME_LAYOUT = "home_layout"
    private const val KEY_WALLPAPER_PRESET = "wallpaper_preset"
    private const val KEY_WALLPAPER_CUSTOM = "wallpaper_custom"
    // v1.6.1: foto profil + latar banner (pola kustom yang sama),
    // gaya/warna teks banner, gaya figur Kantor, foto per anggota
    // Kantor (satu string set "accountId|kind|fileName").
    private const val KEY_BANNER_PROFILE = "banner_profile"
    private const val KEY_BANNER_BG = "banner_bg"
    private const val KEY_TEXT_FONT = "text_font"
    private const val KEY_BANNER_TEXT_COLOR = "banner_text_color"
    private const val KEY_OFFICE_FIGURE = "office_figure"
    private const val KEY_OFFICE_AVATARS = "office_avatars"
    // v1.6.3: zoom foto profil banner + transparansi kartu beranda.
    private const val KEY_PROFILE_ZOOM = "profile_zoom"
    private const val KEY_CARD_TRANSPARENCY = "card_transparency"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getFontScale(context: Context): Float =
        prefs(context).getFloat(KEY_FONT_SCALE, 1f).coerceIn(0.85f, 1.3f)

    fun setFontScale(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_FONT_SCALE, value.coerceIn(0.85f, 1.3f)).apply()
    }

    // v1.7.0: default gaya warna kini Lembut (neumorphism); pilihan
    // yang sudah tersimpan tetap menang.
    fun getThemeStyle(context: Context): String =
        prefs(context).getString(KEY_THEME_STYLE, AppThemeStyle.LEMBUT.id)
            ?: AppThemeStyle.LEMBUT.id

    fun setThemeStyle(context: Context, id: String) {
        prefs(context).edit().putString(KEY_THEME_STYLE, id).apply()
    }

    // v1.5.8: one-time migration flag — see MainActivity seed.
    // A stored "midnight" may be the old v1.5.6 default saved
    // implicitly, never an explicit choice; the first v1.5.8
    // start moves it to Terang once and sets this flag, so a
    // Midnight picked explicitly afterwards is never touched.
    fun isThemeBrightMigrated(context: Context): Boolean =
        prefs(context).getBoolean(KEY_THEME_BRIGHT_MIGRATED, false)

    fun setThemeBrightMigrated(context: Context, migrated: Boolean) {
        prefs(context).edit().putBoolean(KEY_THEME_BRIGHT_MIGRATED, migrated).apply()
    }

    // v1.7.0: bendera migrasi satu kali Terang -> Lembut (pola sama
    // seperti flag bright agar pilihan Terang sesudah migrasi bertahan).
    fun isThemeLembutMigrated(context: Context): Boolean =
        prefs(context).getBoolean(KEY_THEME_LEMBUT_MIGRATED, false)

    fun setThemeLembutMigrated(context: Context, migrated: Boolean) {
        prefs(context).edit().putBoolean(KEY_THEME_LEMBUT_MIGRATED, migrated).apply()
    }

    fun isDataSaver(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DATA_SAVER, false)

    fun setDataSaver(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DATA_SAVER, enabled).apply()
    }

    fun isForceDarkPage(context: Context): Boolean =
        prefs(context).getBoolean(KEY_FORCE_DARK_PAGE, false)

    fun setForceDarkPage(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_FORCE_DARK_PAGE, enabled).apply()
    }

    fun isAutoUpdateCheck(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_UPDATE_CHECK, true)

    fun setAutoUpdateCheck(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_UPDATE_CHECK, enabled).apply()
    }

    fun isAutoQuotaSync(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_QUOTA_SYNC, true)

    fun setAutoQuotaSync(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_QUOTA_SYNC, enabled).apply()
    }

    // Audit (v1.5.3, S16): last in-app update check, so the
    // automatic check in onCreate runs at most once per 24 h.
    fun getLastUpdateCheckMs(context: Context): Long =
        prefs(context).getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun setLastUpdateCheckMs(context: Context, ms: Long) {
        prefs(context).edit().putLong(KEY_LAST_UPDATE_CHECK, ms).apply()
    }

    fun isUpdateCheckDue(context: Context): Boolean =
        System.currentTimeMillis() - getLastUpdateCheckMs(context) >=
            24L * 60L * 60L * 1000L

    // v1.6.0 ala Musang: tata letak beranda (grid/daftar) dan
    // wallpaper (preset gradasi + kustom dari perangkat). Pola
    // yang sama seperti themeStyle/fontScale: UiPrefs owns the
    // key, MainActivity seeds UiSettings dan persist via
    // applyUiSettings. Default grid + tanpa wallpaper = tampilan
    // lama, jadi user lama tidak kaget.
    fun getHomeLayout(context: Context): String =
        prefs(context).getString(KEY_HOME_LAYOUT, HomeLayout.GRID.id)
            ?: HomeLayout.GRID.id

    fun setHomeLayout(context: Context, id: String) {
        prefs(context).edit().putString(KEY_HOME_LAYOUT, id).apply()
    }

    fun getWallpaperPreset(context: Context): String =
        prefs(context).getString(KEY_WALLPAPER_PRESET, HomeWallpaper.NONE.id)
            ?: HomeWallpaper.NONE.id

    fun setWallpaperPreset(context: Context, id: String) {
        prefs(context).edit().putString(KEY_WALLPAPER_PRESET, id).apply()
    }

    fun getCustomWallpaper(context: Context): CustomWallpaper? {
        val raw = prefs(context).getString(KEY_WALLPAPER_CUSTOM, "") ?: ""
        if (raw.isBlank()) return null
        val parts = raw.split("|")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
        return CustomWallpaper(parts[0], parts[1])
    }

    fun setCustomWallpaper(context: Context, custom: CustomWallpaper?) {
        prefs(context).edit().putString(
            KEY_WALLPAPER_CUSTOM,
            custom?.let { "${it.kind}|${it.fileName}" } ?: ""
        ).apply()
    }

    // v1.6.1: foto profil banner + latar banner — string
    // "kind|fileName" yang sama seperti wallpaper kustom.
    private fun parseCustom(raw: String?): CustomWallpaper? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) return null
        return CustomWallpaper(parts[0], parts[1])
    }

    fun getBannerProfile(context: Context): CustomWallpaper? =
        parseCustom(prefs(context).getString(KEY_BANNER_PROFILE, ""))

    fun setBannerProfile(context: Context, custom: CustomWallpaper?) {
        prefs(context).edit().putString(
            KEY_BANNER_PROFILE,
            custom?.let { "${it.kind}|${it.fileName}" } ?: ""
        ).apply()
    }

    fun getBannerBg(context: Context): CustomWallpaper? =
        parseCustom(prefs(context).getString(KEY_BANNER_BG, ""))

    fun setBannerBg(context: Context, custom: CustomWallpaper?) {
        prefs(context).edit().putString(
            KEY_BANNER_BG,
            custom?.let { "${it.kind}|${it.fileName}" } ?: ""
        ).apply()
    }

    fun getTextFont(context: Context): String =
        prefs(context).getString(KEY_TEXT_FONT, BannerTextFont.SANS.id)
            ?: BannerTextFont.SANS.id

    fun setTextFont(context: Context, id: String) {
        prefs(context).edit().putString(KEY_TEXT_FONT, id).apply()
    }

    // v1.6.2: warna teks UTAMA (dulu warna teks banner). String
    // key "banner_text_color" SENGAJA dipertahankan supaya nilai
    // yang tersimpan ikut migrasi lewat MainTextColor.fromId
    // ("surface" -> THEME, "white"/"accent" tetap).
    fun getMainTextColor(context: Context): String =
        prefs(context).getString(KEY_BANNER_TEXT_COLOR, MainTextColor.THEME.id)
            ?: MainTextColor.THEME.id

    fun setMainTextColor(context: Context, id: String) {
        prefs(context).edit().putString(KEY_BANNER_TEXT_COLOR, id).apply()
    }

    fun getOfficeFigure(context: Context): String =
        prefs(context).getString(KEY_OFFICE_FIGURE, OfficeFigureStyle.ROBOT.id)
            ?: OfficeFigureStyle.ROBOT.id

    fun setOfficeFigure(context: Context, id: String) {
        prefs(context).edit().putString(KEY_OFFICE_FIGURE, id).apply()
    }

    // Foto per anggota Kantor: satu entri per akun, format
    // "accountId|kind|fileName". Entri rusak dilewati diam-diam.
    fun getOfficeAvatars(context: Context): Map<String, CustomWallpaper> {
        val raw = prefs(context).getStringSet(KEY_OFFICE_AVATARS, emptySet())
            ?: emptySet()
        return raw.mapNotNull { entry ->
            val parts = entry.split("|")
            if (parts.size != 3 || parts[0].isBlank() ||
                parts[1].isBlank() || parts[2].isBlank()
            ) {
                null
            } else {
                parts[0] to CustomWallpaper(parts[1], parts[2])
            }
        }.toMap()
    }

    fun setOfficeAvatars(context: Context, avatars: Map<String, CustomWallpaper>) {
        val raw = avatars.map { (id, custom) ->
            "$id|${custom.kind}|${custom.fileName}"
        }.toSet()
        prefs(context).edit().putStringSet(KEY_OFFICE_AVATARS, raw).apply()
    }

    // v1.6.3: zoom foto profil banner (1x–2x) + transparansi kartu
    // beranda (0 = pekat … 0.8 = 80% transparan). Pola yang sama
    // dengan fontScale: nilai di luar rentang dijepit saat dibaca.
    fun getProfileZoom(context: Context): Float =
        prefs(context).getFloat(KEY_PROFILE_ZOOM, 1f).coerceIn(1f, 2f)

    fun setProfileZoom(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_PROFILE_ZOOM, value.coerceIn(1f, 2f)).apply()
    }

    fun getCardTransparency(context: Context): Float =
        prefs(context).getFloat(KEY_CARD_TRANSPARENCY, 0f).coerceIn(0f, 0.8f)

    fun setCardTransparency(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_CARD_TRANSPARENCY, value.coerceIn(0f, 0.8f)).apply()
    }
}
