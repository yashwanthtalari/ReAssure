package com.reassure.app.data.schedule

import com.reassure.app.data.db.ScheduleEntity
import java.util.Calendar

/**
 * Pure next-occurrence logic for schedules. Kept free of Android APIs so it can
 * be unit-tested and reused by both the UI and the alarm scheduler.
 */
object SchedulePlanner {

    /**
     * Returns the next time this schedule should fire, or null when a one-off
     * schedule is already in the past.
     */
    fun nextOccurrence(schedule: ScheduleEntity, now: Long = System.currentTimeMillis()): Long? {
        val base = Calendar.getInstance().apply { timeInMillis = schedule.startEpochMs }
        val next = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, base.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, base.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        return when (schedule.repeat) {
            "daily" -> {
                if (next.timeInMillis <= now) next.add(Calendar.DAY_OF_YEAR, 1)
                next.timeInMillis
            }

            "weekly" -> {
                val targetDay = base.get(Calendar.DAY_OF_WEEK)
                while (next.get(Calendar.DAY_OF_WEEK) != targetDay || next.timeInMillis <= now) {
                    next.add(Calendar.DAY_OF_YEAR, 1)
                }
                next.timeInMillis
            }

            else -> schedule.startEpochMs.takeIf { it > now }
        }
    }

    /** True when a one-off schedule has already passed and should not be shown as upcoming. */
    fun isExpired(schedule: ScheduleEntity, now: Long = System.currentTimeMillis()): Boolean =
        schedule.repeat == "none" && schedule.startEpochMs <= now
}
