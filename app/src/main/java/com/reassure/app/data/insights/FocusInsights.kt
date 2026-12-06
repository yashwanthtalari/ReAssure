package com.reassure.app.data.insights

import com.reassure.app.data.db.DailyAnalyticsEntity
import com.reassure.app.data.db.FocusSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DayTotal(val label: String, val minutes: Int, val isToday: Boolean)

/** Pure derivations from stored sessions. No side effects, easy to test. */
object FocusInsights {
    private val dayFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

    fun dayKey(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate().format(dayFormatter)

    fun todayKey(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String =
        dayKey(now, zone)

    fun completedMinutesToday(
        sessions: List<FocusSessionEntity>,
        now: Long = System.currentTimeMillis()
    ): Int {
        val today = todayKey(now)
        return sessions
            .filter {
                it.status == "completed" &&
                    dayKey(it.endEpochMs ?: it.startEpochMs) == today
            }
            .sumOf { it.durationMinutes }
    }

    fun completedSessionsToday(
        sessions: List<FocusSessionEntity>,
        now: Long = System.currentTimeMillis()
    ): Int {
        val today = todayKey(now)
        return sessions.count {
            it.status == "completed" && dayKey(it.endEpochMs ?: it.startEpochMs) == today
        }
    }

    fun lastCompletedSession(sessions: List<FocusSessionEntity>): FocusSessionEntity? =
        sessions.filter { it.status == "completed" }
            .maxByOrNull { it.endEpochMs ?: it.startEpochMs }

    /**
     * Consecutive days with a completed session or recorded focus time. Today
     * counts when present; otherwise the streak is anchored to yesterday so a
     * morning check-in does not reset a real streak.
     */
    fun streakDays(
        sessions: List<FocusSessionEntity>,
        analytics: List<DailyAnalyticsEntity>,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Int {
        val days = HashSet<String>()
        sessions.filter { it.status == "completed" }
            .forEach { days.add(dayKey(it.endEpochMs ?: it.startEpochMs, zone)) }
        analytics.filter { it.productiveMs > 0L }
            .forEach { days.add(it.date) }

        var cursor = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        if (cursor.format(dayFormatter) !in days) cursor = cursor.minusDays(1)

        var streak = 0
        while (cursor.format(dayFormatter) in days) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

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
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val analyticsByDay = analytics.associateBy { it.date }
        val sessionsByDay = sessions
            .filter { it.status == "completed" }
            .groupBy { dayKey(it.endEpochMs ?: it.startEpochMs, zone) }
            .mapValues { entry -> entry.value.sumOf { it.durationMinutes } }

        return (6 downTo 0).map { offset ->
            val date: LocalDate = today.minusDays(offset.toLong())
            val key = date.format(dayFormatter)
            val fromAnalytics = analyticsByDay[key]?.productiveMs?.div(60_000L)?.toInt() ?: 0
            val fromSessions = sessionsByDay[key] ?: 0
            DayTotal(
                label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.US),
                minutes = maxOf(fromAnalytics, fromSessions),
                isToday = date == today
            )
        }
    }

    private fun hourOf(epochMs: Long): Int =
        Calendar.getInstance().apply { time = Date(epochMs) }.get(Calendar.HOUR_OF_DAY)
}
