package com.reassure.app.data.insights

import com.reassure.app.data.db.DailyAnalyticsEntity
import com.reassure.app.data.db.FocusSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DayTotal(val label: String, val minutes: Int, val isToday: Boolean)

/** Pure derivations from stored sessions. No side effects, easy to test. */
object FocusInsights {
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val weekdayFormat = SimpleDateFormat("EEE", Locale.US)

    fun completedMinutesToday(sessions: List<FocusSessionEntity>, now: Long = System.currentTimeMillis()): Int {
        val today = dayFormat.format(Date(now))
        return sessions
            .filter { it.status == "completed" && dayFormat.format(Date(it.endEpochMs ?: it.startEpochMs)) == today }
            .sumOf { it.durationMinutes }
    }

    fun lastCompletedSession(sessions: List<FocusSessionEntity>): FocusSessionEntity? =
        sessions.filter { it.status == "completed" }.maxByOrNull { it.endEpochMs ?: it.startEpochMs }

    fun bestFocusWindow(sessions: List<FocusSessionEntity>): String? {
        val byHour = sessions
            .filter { it.status == "completed" }
            .groupBy { hourOf(it.startEpochMs) }
            .mapValues { entry -> entry.value.sumOf { it.durationMinutes } }
        val best = byHour.maxByOrNull { it.value } ?: return null
        val period = when (best.key) {
            in 5..11 -> "Morning"
            in 12..16 -> "Afternoon"
            in 17..21 -> "Evening"
            else -> "Late night"
        }
        return "$period · ${best.key}:00–${(best.key + 1) % 24}:00"
    }

    fun weeklyTotals(
        analytics: List<DailyAnalyticsEntity>,
        sessions: List<FocusSessionEntity>,
        now: Long = System.currentTimeMillis()
    ): List<DayTotal> {
        val analyticsByDay = analytics.associateBy { it.date }
        val sessionsByDay = sessions
            .filter { it.status == "completed" }
            .groupBy { dayFormat.format(Date(it.endEpochMs ?: it.startEpochMs)) }
            .mapValues { entry -> entry.value.sumOf { it.durationMinutes } }

        val cal = Calendar.getInstance().apply {
            time = Date(now)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val today = dayFormat.format(Date(now))

        return (6 downTo 0).map { offset ->
            cal.add(Calendar.DAY_OF_YEAR, if (offset == 6) -6 else 1)
            val date = dayFormat.format(cal.time)
            val minutes = analyticsByDay[date]?.productiveMs?.div(60_000L)?.toInt()
                ?: sessionsByDay[date] ?: 0
            DayTotal(weekdayFormat.format(cal.time), minutes, date == today)
        }
    }

    private fun hourOf(epochMs: Long): Int =
        Calendar.getInstance().apply { time = Date(epochMs) }.get(Calendar.HOUR_OF_DAY)
}
