package com.mca.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mca.app.ui.AppLanguage
import com.mca.app.ui.AppStrings
import com.mca.app.ui.appStringsFor
import java.util.Locale

/**
 * Generic notifications only. The app never reads, stores or displays
 * assistant message content — unlike the original, there is no
 * 140-character preview anywhere in this codebase. A notification
 * says only that something new arrived for a given account label.
 */
object MuseNotificationHelper {
    const val EXTRA_ACCOUNT_ID = "extra_account_id"
    private const val CHANNEL_MESSAGES = "muse_incoming_messages"
    private const val CHANNEL_APPROVALS = "muse_approvals"
    private const val CHANNEL_QUOTA = "muse_quota_low"
    private const val CHANNEL_SESSION = "muse_session_expired"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as? NotificationManager ?: return
        val s = stringsFor(context)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MESSAGES,
                s.notifications.channelMessages,
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = s.notifications.channelMessagesDesc }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_APPROVALS,
                s.notifications.channelApprovals,
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = s.notifications.channelApprovalsDesc }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_QUOTA,
                s.notifications.channelQuota,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = s.notifications.channelQuotaDesc }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SESSION,
                s.notifications.channelSession,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = s.notifications.channelSessionDesc }
        )
    }

    // v1.5.0: strings for notifications come from the same AppStrings
    // table as the UI (language pref, AUTO = device locale, fallback
    // Indonesian) — never hardcoded here.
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

    /**
     * v1.5.0 (#8): an account's session expired — it needs to sign in
     * again. Only the account label is shown; no session data, token,
     * or chat content is ever in a notification.
     */
    fun showSessionExpired(context: Context, accountId: String, accountName: String) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val s = stringsFor(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_SESSION)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(s.settings.sessionExpiredTitle)
            .setContentText(s.settings.sessionExpiredBody.replace("{n}", accountName))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(buildAccountPendingIntent(context, accountId, 400))
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("session_$accountId").hashCode(), notification)
        }
    }

    /**
     * v1.5.0 (#14): the weekly quota was restored (detected by
     * QuotaSync when used% drops sharply). Tapping opens the app.
     */
    fun showQuotaReset(context: Context) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val s = stringsFor(context)
        val openApp = PendingIntent.getActivity(
            context,
            401,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_QUOTA)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(s.settings.quotaResetTitle)
            .setContentText(s.settings.quotaResetBody)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify("quota_reset".hashCode(), notification)
        }
    }

    /**
     * Peringatan kuota menipis (v1.0.8). Hanya persen dan nama akun —
     * tidak ada isi chat, token, atau data sesi di notifikasi ini.
     */
    fun showLowQuotaWarning(
        context: Context,
        accountId: String,
        accountLabel: String,
        quotaKind: String,
        remainingPercent: Int
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val s = stringsFor(context)
        val contentText = s.notifications.notifQuotaLowBody
            .replace("{n}", quotaKind)
            .replace("{t}", accountLabel)
            .replace("{m}", remainingPercent.toString())
        val notification = NotificationCompat.Builder(context, CHANNEL_QUOTA)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$accountLabel • ${s.notifications.channelQuota}")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(buildAccountPendingIntent(context, accountId, 300))
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("quota_$accountId$quotaKind").hashCode(), notification)
        }
    }

    fun showIncomingMessage(context: Context, accountId: String, accountLabel: String) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val s = stringsFor(context)
        val contentText = s.notifications.notifNewMessageBody.replace("{n}", accountLabel)
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$accountLabel • ${s.notifications.notifNewMessageSuffix}")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildAccountPendingIntent(context, accountId, 100))
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("msg_$accountId").hashCode(), notification)
        }
    }

    fun showApprovalAlert(context: Context, accountId: String, accountLabel: String, count: Int) {
        if (count <= 0 || !canPostNotifications(context)) return
        ensureChannels(context)
        val s = stringsFor(context)
        val contentText = s.notifications.notifApprovalBody
            .replace("{n}", count.toString())
            .replace("{t}", accountLabel)
        val notification = NotificationCompat.Builder(context, CHANNEL_APPROVALS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$accountLabel • ${s.notifications.notifApprovalSuffix}")
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildAccountPendingIntent(context, accountId, 200))
            .build()
        runCatching {
            NotificationManagerCompat.from(context)
                .notify(("appr_$accountId").hashCode(), notification)
        }
    }

    private fun buildAccountPendingIntent(
        context: Context,
        accountId: String,
        requestCodeOffset: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ACCOUNT_ID, accountId)
        }
        return PendingIntent.getActivity(
            context,
            accountId.hashCode() + requestCodeOffset,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }
}
