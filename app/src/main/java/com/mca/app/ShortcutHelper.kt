package com.mca.app

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.mca.app.ui.MuseAccount

/**
 * v1.5.0 (#3): dynamic app shortcuts — long-press the launcher icon
 * to open an account directly. Max 4 (Android shows at most 4-5).
 * No new permission; ShortcutManager is a system API (API 25+,
 * minSdk here is 26).
 */
object ShortcutHelper {
    const val EXTRA_OPEN_ACCOUNT_ID = "open_account_id"
    private const val MAX_SHORTCUTS = 4

    fun publishAccountShortcuts(context: Context, accounts: List<MuseAccount>) {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return
        runCatching {
            if (accounts.isEmpty()) {
                manager.removeAllDynamicShortcuts()
                return
            }
            val shortcuts = accounts.take(MAX_SHORTCUTS).map { account ->
                val intent = Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra(EXTRA_OPEN_ACCOUNT_ID, account.id)
                    // Also set the existing notification extra, so the
                    // account opens with the CURRENT MainActivity code
                    // (handleNotificationIntent) even before the merger
                    // wires the "open_account_id" extra.
                    putExtra(MuseNotificationHelper.EXTRA_ACCOUNT_ID, account.id)
                }
                ShortcutInfo.Builder(context, "open_account_${account.id}")
                    .setShortLabel(account.label)
                    .setLongLabel(account.label)
                    .setIcon(Icon.createWithResource(context, R.drawable.launcher_m))
                    .setIntent(intent)
                    .build()
            }
            manager.setDynamicShortcuts(shortcuts)
        }
    }
}
