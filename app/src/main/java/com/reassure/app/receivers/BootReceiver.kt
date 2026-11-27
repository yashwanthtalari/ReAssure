package com.reassure.app.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.reassure.app.data.SessionManager

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            SessionManager.restore(context)
            val s = SessionManager.current()
            if (s.running && !s.paused && System.currentTimeMillis() < s.endEpochMs) {
                val i = Intent(context, com.reassure.app.services.FocusTimerService::class.java)
                context.startForegroundService(i)
            }
        }
    }
}