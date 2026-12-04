package com.mca.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.mca.app.AccountRepository
import com.mca.app.MainActivity
import com.mca.app.MuseNotificationHelper
import com.mca.app.R
import com.mca.app.ShortcutHelper
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.AppStrings
import com.mca.app.ui.appStringsFor
import java.util.Locale
import org.json.JSONArray

/**
 * v1.5.0 (#19): home-screen widget — first account + weekly quota %.
 *
 * Reads SharedPreferences directly (NOT AccountRepository: its
 * loadAccounts() would CREATE a default "Muse 1" account on a fresh
 * install as a side effect). Never crashes when there is no account
 * yet — it shows an empty state instead. Tapping the widget opens
 * the app, straight into that account when one exists.
 *
 * Refresh: no periodic update (updatePeriodMillis=0). QuotaSync
 * sends APPWIDGET_UPDATE after each quota capture, and MainActivity
 * can do the same after opening an account.
 */
class McsafeWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { widgetId ->
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        widgetId: Int
    ) {
        val first = readFirstAccount(context)
        val views = RemoteViews(context.packageName, R.layout.widget_mcsafe)
        val s = stringsFor(context)
        if (first.label == null) {
            views.setTextViewText(R.id.widget_account_name, s.misc.widgetNoAccount)
            views.setTextViewText(R.id.widget_quota, s.misc.widgetAddAccount)
        } else {
            views.setTextViewText(R.id.widget_account_name, first.label)
            views.setTextViewText(
                R.id.widget_quota,
                if (first.weeklyUsed != null) s.misc.widgetWeeklyUsed.replace("{n}", first.weeklyUsed.toString())
                else s.misc.widgetQuotaNotSynced
            )
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (first.id != null) {
                putExtra(ShortcutHelper.EXTRA_OPEN_ACCOUNT_ID, first.id)
                // Also set the existing notification extra, so the
                // account opens with the CURRENT MainActivity code
                // even before the merger wires "open_account_id".
                putExtra(MuseNotificationHelper.EXTRA_ACCOUNT_ID, first.id)
            }
        }
        val pending = PendingIntent.getActivity(
            context, widgetId, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, pending)
        appWidgetManager.updateAppWidget(widgetId, views)
    }

    private data class FirstAccount(
        val label: String?,
        val id: String?,
        val weeklyUsed: Int?
    )

    private fun readFirstAccount(context: Context): FirstAccount {
        return runCatching {
            // Key names must match AccountRepository (PREFS_NAME /
            // KEY_ACCOUNTS) and its accounts JSON fields.
            val prefs = context.getSharedPreferences(
                "muse_multi_safe_accounts", Context.MODE_PRIVATE
            )
            val raw = prefs.getString("accounts_json", null)
                ?: return FirstAccount(null, null, null)
            val array = JSONArray(raw)
            if (array.length() == 0) return FirstAccount(null, null, null)
            val obj = array.getJSONObject(0)
            val label = obj.optString("label", "").takeIf { it.isNotBlank() }
            val id = obj.optString("id", "").takeIf { it.isNotBlank() }
            val weeklyUsed = obj.optJSONObject("usageQuota")
                ?.optInt("weeklyUsedPercent", -1)
                ?.takeIf { it in 0..100 }
            FirstAccount(label, id, weeklyUsed)
        }.getOrDefault(FirstAccount(null, null, null))
    }

    // v1.5.0 — pass 2: widget strings from the same AppStrings table
    // as the UI (language pref, AUTO = device locale, fallback ID).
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
}
