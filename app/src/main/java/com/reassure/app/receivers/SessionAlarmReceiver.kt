package com.reassure.app.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.data.schedule.ScheduleAlarms
import com.reassure.app.data.schedule.SchedulePlanner
import com.reassure.app.services.FocusTimerService
import com.reassure.app.services.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Fires a scheduled session, then re-arms the next occurrence for repeating
 * schedules. One-shot alarms are used so Doze never silently drops the chain.
 */
class SessionAlarmReceiver : BroadcastReceiver() {
    companion object {
        const val EXTRA_SCHEDULE_ID = "schedule_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_DURATION = "duration_min"
        const val EXTRA_REPEAT = "repeat"
        private const val TAG = "SessionAlarm"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() }
            ?: "Focus session"
        val durationMin = intent.getIntExtra(EXTRA_DURATION, 25).coerceIn(1, 240)
        val repeat = intent.getStringExtra(EXTRA_REPEAT) ?: "none"
        val scheduleId = intent.getLongExtra(EXTRA_SCHEDULE_ID, 0L)

        Notifications.simple(
            context,
            Notifications.CHANNEL_REMINDER,
            "Focus: $title",
            "$durationMin minute session starts now",
            4000 + (scheduleId % 1000).toInt()
        )

        try {
            FocusTimerService.start(context, durationMin * 60_000L, "focus", false, null)
        } catch (e: Exception) {
            Log.w(TAG, "Could not start the scheduled session", e)
        }

        if (scheduleId <= 0L || repeat == "none") return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val dao = DatabaseProvider.get(context).dao()
                val schedule = dao.scheduleById(scheduleId)
                if (schedule != null) {
                    val next = SchedulePlanner.nextOccurrence(schedule)
                    if (next != null) {
                        dao.updateScheduleTime(scheduleId, next)
                        ScheduleAlarms.set(
                            context,
                            scheduleId,
                            schedule.title,
                            next,
                            schedule.durationMinutes,
                            schedule.repeat
                        )
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not re-arm repeating schedule", e)
            } finally {
                pending.finish()
            }
        }
    }
}
