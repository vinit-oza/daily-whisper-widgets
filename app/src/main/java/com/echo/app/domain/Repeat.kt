package com.echo.app.domain

import com.echo.app.data.ReminderEntity
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

enum class RepeatType(val label: String) {
    ONCE("Once"), DAILY("Daily"), WEEKDAYS("Weekdays"), DAYS("Chosen days"),
    EVERY_N_HOURS("Every N hours"), MONTHLY("Monthly"),
}

/** Pure schedule description. Dates are local dates, so time zone and DST never shift a "day". */
data class RepeatRule(
    val type: RepeatType,
    val startDate: LocalDate,
    val hour: Int,
    val minute: Int,
    val daysMask: Int = 0,
    val intervalHours: Int = 4,
    val windowStartMin: Int = 8 * 60,
    val windowEndMin: Int = 22 * 60,
    val dayOfMonth: Int = 1,
) {
    /** Does this rule fire on [date] at all? */
    fun occursOn(date: LocalDate): Boolean {
        if (date.isBefore(startDate)) return false
        return when (type) {
            RepeatType.ONCE -> date == startDate
            RepeatType.DAILY, RepeatType.EVERY_N_HOURS -> true
            RepeatType.WEEKDAYS -> date.dayOfWeek.value in 1..5
            RepeatType.DAYS -> daysMask and (1 shl (date.dayOfWeek.value - 1)) != 0
            RepeatType.MONTHLY -> {
                val dom = dayOfMonth.coerceIn(1, YearMonth.from(date).lengthOfMonth())
                date.dayOfMonth == dom
            }
        }
    }

    /** Times of day this rule fires on a day it occurs. Sorted. */
    fun timesOnDay(): List<LocalTime> {
        if (type != RepeatType.EVERY_N_HOURS) return listOf(LocalTime.of(hour, minute))
        val step = (intervalHours.coerceAtLeast(1)) * 60
        val out = mutableListOf<LocalTime>()
        var m = windowStartMin
        while (m <= windowEndMin && m < 24 * 60) { out += LocalTime.of(m / 60, m % 60); m += step }
        return out.ifEmpty { listOf(LocalTime.of(hour, minute)) }
    }

    fun minutesOnDay(): List<Int> = timesOnDay().map { it.hour * 60 + it.minute }

    /** The first firing strictly after [after], or null (a finished one-off). */
    fun nextAfter(after: LocalDateTime): LocalDateTime? {
        var d = maxOf(after.toLocalDate(), startDate)
        repeat(800) {
            if (occursOn(d)) {
                for (t in timesOnDay()) {
                    val c = LocalDateTime.of(d, t)
                    if (c.isAfter(after)) return c
                }
            }
            if (type == RepeatType.ONCE && d > startDate) return null
            d = d.plusDays(1)
        }
        return null
    }

    companion object {
        fun from(r: ReminderEntity) = RepeatRule(
            type = runCatching { RepeatType.valueOf(r.repeatType) }.getOrDefault(RepeatType.DAILY),
            startDate = LocalDate.ofEpochDay(r.startEpochDay),
            hour = r.hour, minute = r.minute, daysMask = r.daysMask,
            intervalHours = r.intervalHours, windowStartMin = r.windowStartMin,
            windowEndMin = r.windowEndMin, dayOfMonth = r.dayOfMonth,
        )

        fun dayBit(d: DayOfWeek) = 1 shl (d.value - 1)
    }
}

/** Repeating reminders (the ones that can have a streak). */
fun RepeatRule.isStreakable() = type != RepeatType.ONCE
