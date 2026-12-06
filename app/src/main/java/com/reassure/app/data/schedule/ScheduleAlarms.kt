package com.reassure.app.data.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.reassure.app.data.db.DatabaseProvider
import com.reassure.app.data.db.ScheduleEntity
import com.reassure.app.receivers.SessionAlarmReceiver

/**
 * One-shot exact alarms, re-armed after each fire. This is more reliable than
 * setRepeating(), which is inexact and is cleared on reboot.
 */
object ScheduleAlarms {
    private const val TAG = "ScheduleAlarms"

    fun schedule(context: Context, schedule: ScheduleEntity, now: Long = System.currentTimeMillis()) {
        val at = SchedulePlanner.nextOccurrence(schedule, now)
        if (at == null) {
            cancel(context, schedule.id)
            return
        }
        set(context, schedule.id, schedule.title, at, schedule.durationMinutes, schedule.repeat)
    }

    fun set(
        context: Context,
        id: Long,
        title: String,
        at: Long,
        durationMinutes: Int,
        repeat: String
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingIntent(context, id, title, durationMinutes, repeat)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S &&
                !am.canScheduleExactAlarms()
            ) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            // Exact-alarm permission was revoked between the check and the call.
            Log.w(TAG, "Falling back to inexact alarm", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun cancel(context: Context, id: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pendingIntent(context, id, "", 0, "none"))
    }

    /** Called at boot and app start: Android drops alarms on reboot/force-stop. */
    suspend fun rescheduleAll(context: Context, now: Long = System.currentTimeMillis()) {
        val schedules = DatabaseProvider.get(context).dao().schedulesOnce()
        schedules.forEach { schedule(context, it, now) }
    }

    private fun pendingIntent(
        context: Context,
        id: Long,
        title: String,
        durationMinutes: Int,
        repeat: String
    ): PendingIntent {
        val intent = Intent(context, SessionAlarmReceiver::class.java).apply {
            putExtra(SessionAlarmReceiver.EXTRA_SCHEDULE_ID, id)
            putExtra(SessionAlarmReceiver.EXTRA_TITLE, title)
            putExtra(SessionAlarmReceiver.EXTRA_DURATION, durationMinutes)
            putExtra(SessionAlarmReceiver.EXTRA_REPEAT, repeat)
        }
        return PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
