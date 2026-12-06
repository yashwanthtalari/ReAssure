package com.reassure.app.services

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.reassure.app.MainActivity
import com.reassure.app.R

object Notifications {
    const val CHANNEL_FOCUS = "focus"
    const val CHANNEL_REMINDER = "reminder"
    const val CHANNEL_BLOCK = "block"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(CHANNEL_FOCUS, "Focus session", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CHANNEL_REMINDER, "Reminders", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_BLOCK, "Restrictions", NotificationManager.IMPORTANCE_HIGH)
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 0, intent, flags)
    }

    fun focusNotification(
        context: Context,
        title: String,
        text: String,
        progress: Int,
        showStop: Boolean = true,
        indeterminate: Boolean = false
    ): android.app.Notification {
        ensureChannels(context)
        val stopIntent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            2,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent(context))
        if (indeterminate) {
            builder.setProgress(0, 0, true)
        } else {
            builder.setProgress(100, progress.coerceIn(0, 100), false)
        }
        if (showStop) builder.addAction(R.drawable.ic_stat_focus, "Stop", stopPending)
        return builder.build()
    }

    fun vpnNotification(context: Context, text: String): android.app.Notification {
        ensureChannels(context)
        val stopIntent = Intent(context, WebsiteVpnService::class.java).apply {
            action = WebsiteVpnService.ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            context,
            3,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_BLOCK)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle("Assured Focus filter")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent(context))
            .addAction(R.drawable.ic_stat_focus, "Stop", stopPending)
            .build()
    }

    fun simple(context: Context, channel: String, title: String, text: String, id: Int) {
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(id, notification)
    }
}
