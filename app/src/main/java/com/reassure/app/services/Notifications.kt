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
        val nm = context.getSystemService(NotificationManager::class.java)
        val channels = listOf(
            NotificationChannel(CHANNEL_FOCUS, "Focus session", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CHANNEL_REMINDER, "Reminders", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_BLOCK, "Restrictions", NotificationManager.IMPORTANCE_HIGH)
        )
        channels.forEach { nm.createNotificationChannel(it) }
    }

    fun openAppIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 0, intent, flags)
    }

    fun focusNotification(context: Context, title: String, text: String, progress: Int): android.app.Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_FOCUS)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, progress, false)
            .setContentIntent(openAppIntent(context))
            .build()
    }

    fun simple(context: Context, channel: String, title: String, text: String, id: Int) {
        ensureChannels(context)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_focus)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(id, n)
    }
}