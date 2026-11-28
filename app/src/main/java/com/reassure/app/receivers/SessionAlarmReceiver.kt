package com.reassure.app.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.reassure.app.services.Notifications

class SessionAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Focus session reminder"
        val text = intent.getStringExtra("text") ?: "Your scheduled session is starting."
        Notifications.simple(context, Notifications.CHANNEL_REMINDER, title, text, (System.currentTimeMillis() % 100000).toInt())
        val durationMin = intent.getIntExtra("duration_min", 25)
        com.reassure.app.services.FocusTimerService.start(context, durationMin * 60_000L, "focus", false, null)
    }
}