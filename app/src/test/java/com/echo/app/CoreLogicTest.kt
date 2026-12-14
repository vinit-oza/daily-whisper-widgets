package com.echo.app

import com.echo.app.domain.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CoreLogicTest {
    private val start = LocalDate.of(2026, 1, 5) // Monday

    private fun rule(t: RepeatType, mask: Int = 0) = RepeatRule(t, start, 9, 0, daysMask = mask)

    @Test fun weekdaysSkipWeekend() {
        val next = rule(RepeatType.WEEKDAYS).nextAfter(LocalDateTime.of(2026, 1, 9, 10, 0)) // Fri after 9
        assertEquals(LocalDate.of(2026, 1, 12), next!!.toLocalDate())
    }

    @Test fun onceFinishes() {
        assertNull(rule(RepeatType.ONCE).nextAfter(LocalDateTime.of(2026, 1, 6, 0, 0)))
    }

    @Test fun monthlyClampsToShortMonth() {
        val r = RepeatRule(RepeatType.MONTHLY, start, 9, 0, dayOfMonth = 31)
        assertTrue(r.occursOn(LocalDate.of(2026, 2, 28)))
        assertFalse(r.occursOn(LocalDate.of(2026, 2, 27)))
    }

    @Test fun everyNHoursTimes() {
        val r = RepeatRule(RepeatType.EVERY_N_HOURS, start, 9, 0, intervalHours = 4, windowStartMin = 480, windowEndMin = 1200)
        assertEquals(listOf(480, 720, 960, 1200), r.minutesOnDay())
    }

    @Test fun streakCountsConsecutiveDone() {
        val r = rule(RepeatType.DAILY)
        val today = start.plusDays(3)
        val logs = (0..2).associate { (start.plusDays(it.toLong()).toEpochDay() to 540) to Outcome.DONE }
        assertEquals(3, StreakCalculator.compute(r, logs, today, 0).current)
    }

    @Test fun skipBreaksStreak() {
        val r = rule(RepeatType.DAILY)
        val today = start.plusDays(3)
        val logs = mapOf(
            (start.toEpochDay() to 540) to Outcome.DONE,
            (start.plusDays(1).toEpochDay() to 540) to Outcome.SKIPPED,
            (start.plusDays(2).toEpochDay() to 540) to Outcome.DONE,
        )
        assertEquals(1, StreakCalculator.compute(r, logs, today, 0).current)
    }

    @Test fun weekdayReminderKeepsStreakOverWeekend() {
        val r = rule(RepeatType.WEEKDAYS)
        val days = listOf(0L, 1, 2, 3, 4, 7) // Mon..Fri, next Mon
        val logs = days.associate { (start.plusDays(it).toEpochDay() to 540) to Outcome.DONE }
        assertEquals(6, StreakCalculator.compute(r, logs, start.plusDays(8), 0).current)
    }

    @Test fun pickerWalksEveryItemOnce() {
        for (n in listOf(1, 2, 7, 232, 7919, 10000)) {
            val seen = (0 until n).map { DailyPicker.indexFor(n, 20000L + it, 0) }.toSet()
            assertEquals("n=$n", n, seen.size)
        }
    }
}
