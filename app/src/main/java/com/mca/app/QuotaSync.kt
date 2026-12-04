package com.mca.app

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.mca.app.ui.MuseAccount
import com.mca.app.ui.UiPrefs
import com.mca.app.widget.McsafeWidget

/**
 * v1.5.0 (#9, #14): automatic quota sync + weekly-reset detection.
 *
 * The actual sync still goes through the existing WebView path:
 * SafeWebViewManager.scanUsageNow() injects the quota JS, the bridge
 * reports back via onUsageParsed, and MainActivity.handleUsageCaptured
 * saves the numbers. This object only decides WHEN to trigger it and
 * watches the results for a weekly reset.
 *
 * Reset detection must be fed from MainActivity.handleUsageCaptured
 * (the merger adds one line there): QuotaSync.onQuotaCaptured() is
 * called with each fresh weeklyUsedPercent. It compares against the
 * last snapshot in prefs ("quota_snapshot_<accountId>"); a drop of
 * more than 10 points means the weekly quota was restored.
 */
object QuotaSync {
    private const val SNAPSHOT_PREFIX = "quota_snapshot_"
    private const val RESET_DROP_POINTS = 10
    // Must match AccountRepository.PREFS_NAME / UiPrefs.PREFS_NAME.
    private const val PREFS_NAME = "muse_multi_safe_accounts"

    /**
     * Trigger a quota sync for accounts that already have a warm
     * WebView. Runs only when auto-sync is on AND (data saver is off
     * OR the device is on Wi-Fi). Cold accounts are skipped — waking
     * them just to sync would cost RAM for nothing.
     *
     * The webViewManager/accounts parameters have defaults so the
     * 1-arg call QuotaSync.maybeAutoSync(context) still compiles;
     * MainActivity passes its own manager + account list.
     */
    fun maybeAutoSync(
        context: Context,
        webViewManager: SafeWebViewManager? = null,
        accounts: List<MuseAccount> = emptyList()
    ) {
        if (!UiPrefs.isAutoQuotaSync(context)) return
        if (UiPrefs.isDataSaver(context) && !isOnWifi(context)) return
        val manager = webViewManager ?: return
        var triggered = false
        accounts.forEach { account ->
            manager.getCachedWebView(account.id)?.let { webView ->
                manager.scanUsageNow(webView)
                triggered = true
            }
        }
        if (triggered) refreshWidget(context)
    }

    /**
     * Called with each fresh weeklyUsedPercent (wired by the merger
     * into MainActivity.handleUsageCaptured). Notifies once when the
     * weekly quota is restored, then stores the new snapshot.
     */
    fun onQuotaCaptured(context: Context, accountId: String, usedPercent: Int?) {
        val used = usedPercent ?: return
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = SNAPSHOT_PREFIX + accountId
        val previous = prefs.getInt(key, -1).takeIf { it in 0..100 }
        if (previous != null && used < previous - RESET_DROP_POINTS) {
            MuseNotificationHelper.showQuotaReset(context)
        }
        prefs.edit().putInt(key, used.coerceIn(0, 100)).apply()
        refreshWidget(context)
    }

    internal fun isOnWifi(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        cm.getNetworkCapabilities(network)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    }.getOrDefault(false)
    // NOTE: without ACCESS_NETWORK_STATE declared in the manifest the
    // calls above can throw or return null. runCatching treats that as
    // "not Wi-Fi", so a data-saver user never syncs over an
    // unverifiable network. No new permission was added for this
    // (task rule); the code fails safe instead.

    private fun refreshWidget(context: Context) {
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, McsafeWidget::class.java)
            )
            if (ids.isEmpty()) return
            // Audit fix: the broadcast used to be implicit (action
            // only). An implicit broadcast never reaches a receiver
            // with exported=false, so the widget never refreshed
            // after a quota capture. Address it explicitly.
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).apply {
                component = ComponentName(context, McsafeWidget::class.java)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            context.sendBroadcast(intent)
        }
    }
}
