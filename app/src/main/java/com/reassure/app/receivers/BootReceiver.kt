package com.reassure.app.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.reassure.app.data.SessionManager
import com.reassure.app.data.schedule.ScheduleAlarms
import com.reassure.app.services.FocusTimerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Restores both halves of the infrastructure after a reboot: an active timer
 * (the service decides whether it is expired) and every saved schedule alarm.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        SessionManager.restore(context)
        val session = SessionManager.current()
        if (session.running && !session.paused) {
            try {
                // A null action tells the service to resume, not cancel.
                context.startForegroundService(Intent(context, FocusTimerService::class.java))
            } catch (e: Exception) {
                Log.w("BootReceiver", "Could not restore the running session", e)
            }
        }

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                ScheduleAlarms.rescheduleAll(context)
            } catch (e: Exception) {
                Log.w("BootReceiver", "Could not restore schedule alarms", e)
            } finally {
                pending.finish()
            }
        }
    }
}
