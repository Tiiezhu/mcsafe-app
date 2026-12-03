package com.museai.safecontainer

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

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE)
            as? NotificationManager ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_MESSAGES,
                "Pesan Masuk Muse",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Notifikasi generik: ada pesan baru di akun Muse" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_APPROVALS,
                "Persetujuan Muse",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Notifikasi generik: ada persetujuan menunggu" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_QUOTA,
                "Kuota Menipis",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply { description = "Peringatan saat kuota Muse tersisa di bawah 20%" }
        )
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
        val contentText = "Kuota $quotaKind akun $accountLabel tersisa $remainingPercent%"
        val notification = NotificationCompat.Builder(context, CHANNEL_QUOTA)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$accountLabel • Kuota Menipis")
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
        val contentText = "Ada pesan baru di akun $accountLabel"
        val notification = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$accountLabel • Pesan Baru")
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
        val contentText = "$count permintaan persetujuan menunggu di $accountLabel"
        val notification = NotificationCompat.Builder(context, CHANNEL_APPROVALS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$accountLabel • Approval Dibutuhkan")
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
