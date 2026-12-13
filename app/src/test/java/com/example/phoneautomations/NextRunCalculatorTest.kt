package com.example.phoneautomations

import com.example.phoneautomations.data.RepeatMode
import com.example.phoneautomations.data.TriggerConfig
import com.example.phoneautomations.scheduler.NextRunCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class NextRunCalculatorTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun cal(year: Int, monthZeroBased: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(utc).apply {
            set(year, monthZeroBased, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun field(millis: Long, f: Int): Int =
        Calendar.getInstance(utc).apply { timeInMillis = millis }.get(f)

    @Test
    fun timeLaterToday_schedulesSameDay() {
        val now = cal(2026, Calendar.JUNE, 10, 8, 30)
        val next = NextRunCalculator.computeNextRunMillis(
            TriggerConfig(hour = 14, minute = 15, repeatMode = RepeatMode.ONCE),
            now,
            utc,
        )
        assertEquals(10, field(next, Calendar.DAY_OF_MONTH))
        assertEquals(14, field(next, Calendar.HOUR_OF_DAY))
        assertEquals(15, field(next, Calendar.MINUTE))
    }

    @Test
    fun timeAlreadyPassedToday_schedulesTomorrow() {
        val now = cal(2026, Calendar.JUNE, 10, 18, 0)
        val next = NextRunCalculator.computeNextRunMillis(
            TriggerConfig(hour = 9, minute = 45, repeatMode = RepeatMode.DAILY),
            now,
            utc,
        )
        assertEquals(11, field(next, Calendar.DAY_OF_MONTH))
        assertEquals(9, field(next, Calendar.HOUR_OF_DAY))
        assertEquals(45, field(next, Calendar.MINUTE))
    }

    @Test
    fun weekdayRule_picksNextMatchingDay() {
        // 2026-06-10 is a Wednesday
        val wednesday = cal(2026, Calendar.JUNE, 10, 10, 0)
        val next = NextRunCalculator.computeNextRunMillis(
            TriggerConfig(
                hour = 7,
                minute = 30,
                repeatMode = RepeatMode.WEEKDAYS,
                weekdays = setOf(Calendar.FRIDAY, Calendar.MONDAY),
            ),
            wednesday,
            utc,
        )
        assertEquals(Calendar.FRIDAY, field(next, Calendar.DAY_OF_WEEK))
        assertEquals(12, field(next, Calendar.DAY_OF_MONTH))
        assertEquals(7, field(next, Calendar.HOUR_OF_DAY))
        assertEquals(30, field(next, Calendar.MINUTE))
    }

    @Test
    fun dailyRuleAcrossMidnight_schedulesNextMorning() {
        val lateNight = cal(2026, Calendar.DECEMBER, 31, 23, 55)
        val next = NextRunCalculator.computeNextRunMillis(
            TriggerConfig(hour = 0, minute = 5, repeatMode = RepeatMode.DAILY),
            lateNight,
            utc,
        )
        assertEquals(2027, field(next, Calendar.YEAR))
        assertEquals(Calendar.JANUARY, field(next, Calendar.MONTH))
        assertEquals(1, field(next, Calendar.DAY_OF_MONTH))
        assertEquals(0, field(next, Calendar.HOUR_OF_DAY))
        assertEquals(5, field(next, Calendar.MINUTE))
    }
}
