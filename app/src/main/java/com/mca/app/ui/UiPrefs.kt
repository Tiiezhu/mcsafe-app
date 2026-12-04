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
    private const val KEY_DATA_SAVER = "data_saver"
    private const val KEY_FORCE_DARK_PAGE = "force_dark_page"
    private const val KEY_AUTO_UPDATE_CHECK = "auto_update_check"
    private const val KEY_AUTO_QUOTA_SYNC = "auto_quota_sync"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getFontScale(context: Context): Float =
        prefs(context).getFloat(KEY_FONT_SCALE, 1f).coerceIn(0.85f, 1.3f)

    fun setFontScale(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_FONT_SCALE, value.coerceIn(0.85f, 1.3f)).apply()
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
}
