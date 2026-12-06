package com.reassure.app.data.schedule

import com.reassure.app.data.db.ScheduleEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SchedulePlannerTest {

    @Test
    fun dailySchedule_returnsTodayWhenTheTimeHasNotPassed() {
        val base = at(hour = 23, minute = 30, dayOffset = 0)
        val now = at(hour = 12, minute = 0, dayOffset = 0)
        val next = SchedulePlanner.nextOccurrence(schedule(base, "daily"), now)!!

        val nextCalendar = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(23, nextCalendar.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, nextCalendar.get(Calendar.MINUTE))
        assertTrue(next > now)
        assertTrue(next - now < 24 * 3_600_000L)
    }

    @Test
    fun dailySchedule_rollsToTomorrowWhenTheTimeHasPassed() {
        val base = at(hour = 9, minute = 0, dayOffset = 0)
        val now = at(hour = 10, minute = 0, dayOffset = 0)
        val next = SchedulePlanner.nextOccurrence(schedule(base, "daily"), now)!!

        val nextCalendar = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(9, nextCalendar.get(Calendar.HOUR_OF_DAY))
        assertTrue(next > now)
        assertTrue(next - now <= 24 * 3_600_000L)
    }

    @Test
    fun weeklySchedule_returnsTheSameWeekdayNextWeekAfterTheTimePasses() {
        val base = at(hour = 9, minute = 0, dayOffset = 0)
        val now = at(hour = 10, minute = 0, dayOffset = 0)
        val next = SchedulePlanner.nextOccurrence(schedule(base, "weekly"), now)!!

        val baseCalendar = Calendar.getInstance().apply { timeInMillis = base }
        val nextCalendar = Calendar.getInstance().apply { timeInMillis = next }
        assertEquals(baseCalendar.get(Calendar.DAY_OF_WEEK), nextCalendar.get(Calendar.DAY_OF_WEEK))
        assertEquals(9, nextCalendar.get(Calendar.HOUR_OF_DAY))
        assertTrue(next - now >= 6 * 86_400_000L)
    }

    @Test
    fun oneOffScheduleInTheFutureIsReturnedUnchanged() {
        val now = System.currentTimeMillis()
        val base = now + 2 * 3_600_000L
        assertEquals(base, SchedulePlanner.nextOccurrence(schedule(base, "none"), now))
    }

    @Test
    fun oneOffScheduleInThePastIsExpired() {
        val now = System.currentTimeMillis()
        val base = now - 2 * 3_600_000L
        assertNull(SchedulePlanner.nextOccurrence(schedule(base, "none"), now))
        assertTrue(SchedulePlanner.isExpired(schedule(base, "none"), now))
    }

    private fun at(hour: Int, minute: Int, dayOffset: Int): Long =
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun schedule(start: Long, repeat: String) = ScheduleEntity(
        id = 1,
        title = "Focus",
        startEpochMs = start,
        durationMinutes = 25,
        repeat = repeat
    )
}
