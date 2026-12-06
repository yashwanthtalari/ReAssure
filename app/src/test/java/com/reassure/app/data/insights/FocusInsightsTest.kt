package com.reassure.app.data.insights

import com.reassure.app.data.db.DailyAnalyticsEntity
import com.reassure.app.data.db.FocusSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Calendar

class FocusInsightsTest {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val today: LocalDate = LocalDate.now()

    private fun epochDaysAgo(daysAgo: Long, hour: Int = 12): Long =
        today.minusDays(daysAgo).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun completedMinutesToday_countsOnlyCompletedSessionsOnTheGivenDay() {
        val now = epochDaysAgo(0)
        val sessions = listOf(
            session(id = 1, minutes = 25, status = "completed", end = now),
            session(id = 2, minutes = 50, status = "completed", end = epochDaysAgo(1)),
            session(id = 3, minutes = 15, status = "cancelled", end = now)
        )

        assertEquals(25, FocusInsights.completedMinutesToday(sessions, now))
    }

    @Test
    fun completedSessionsToday_countsOnlyCompletedSessionsOnTheGivenDay() {
        val now = epochDaysAgo(0)
        val sessions = listOf(
            session(id = 1, minutes = 25, status = "completed", end = now),
            session(id = 2, minutes = 25, status = "completed", end = now),
            session(id = 3, minutes = 50, status = "cancelled", end = now),
            session(id = 4, minutes = 50, status = "completed", end = epochDaysAgo(1))
        )

        assertEquals(2, FocusInsights.completedSessionsToday(sessions, now))
    }

    @Test
    fun streakDays_anchorsToYesterdayWhenTodayHasNoActivity() {
        val sessions = listOf(
            session(id = 1, minutes = 25, status = "completed", end = epochDaysAgo(1)),
            session(id = 2, minutes = 25, status = "completed", end = epochDaysAgo(2))
        )

        assertEquals(
            2,
            FocusInsights.streakDays(sessions, emptyList(), now = epochDaysAgo(0), zone = zone)
        )
    }

    @Test
    fun streakDays_countsAnalyticsRowsAndStopsAtAGap() {
        val analytics = listOf(
            DailyAnalyticsEntity(today.toString(), 25 * 60_000L, 0L, 1),
            DailyAnalyticsEntity(today.minusDays(1).toString(), 25 * 60_000L, 0L, 1),
            DailyAnalyticsEntity(today.minusDays(3).toString(), 25 * 60_000L, 0L, 1)
        )

        assertEquals(
            2,
            FocusInsights.streakDays(emptyList(), analytics, now = epochDaysAgo(0), zone = zone)
        )
    }

    @Test
    fun bestFocusWindow_returnsTheHighestTotalHour() {
        val cal = Calendar.getInstance()
        val morning = cal.apply {
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
        }.timeInMillis
        val evening = cal.apply { set(Calendar.HOUR_OF_DAY, 19) }.timeInMillis

        val sessions = listOf(
            session(id = 1, minutes = 25, status = "completed", start = morning, end = morning),
            session(id = 2, minutes = 50, status = "completed", start = evening, end = evening)
        )

        val window = FocusInsights.bestFocusWindow(sessions)
        assertTrue(window!!.startsWith("Evening"))
        assertTrue(window.contains("19:00"))
    }

    @Test
    fun weeklyTotals_returnsSevenDaysWithTodayLast() {
        val weekly = FocusInsights.weeklyTotals(emptyList(), emptyList())
        assertEquals(7, weekly.size)
        assertTrue(weekly.last().isToday)
    }

    @Test
    fun weeklyTotals_prefersRecordedAnalyticsWithoutDoubleCounting() {
        val todayKey = FocusInsights.dayKey(epochDaysAgo(0), zone)
        val analytics = listOf(
            DailyAnalyticsEntity(todayKey, 50 * 60_000L, 0L, 2)
        )
        val sessions = listOf(
            session(id = 1, minutes = 25, status = "completed", end = epochDaysAgo(0)),
            session(id = 2, minutes = 25, status = "completed", end = epochDaysAgo(0))
        )

        val weekly = FocusInsights.weeklyTotals(analytics, sessions, epochDaysAgo(0))
        assertEquals(50, weekly.last().minutes)
    }

    private fun session(
        id: Long,
        minutes: Int,
        status: String,
        start: Long = System.currentTimeMillis(),
        end: Long = start
    ) = FocusSessionEntity(
        id = id,
        type = "focus",
        durationMinutes = minutes,
        startEpochMs = start,
        endEpochMs = end,
        status = status,
        tag = "Study"
    )
}
