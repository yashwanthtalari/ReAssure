package com.reassure.app.data.insights

import com.reassure.app.data.db.FocusSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class FocusInsightsTest {

    @Test
    fun completedMinutesToday_countsOnlyCompletedSessionsOnTheGivenDay() {
        val now = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sessions = listOf(
            session(id = 1, minutes = 25, status = "completed", end = now),
            session(id = 2, minutes = 50, status = "completed", end = now - 86_400_000L),
            session(id = 3, minutes = 15, status = "cancelled", end = now)
        )

        assertEquals(25, FocusInsights.completedMinutesToday(sessions, now))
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
