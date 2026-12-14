package com.echo.app.domain

import java.time.LocalDate

enum class Outcome { PENDING, DONE, SKIPPED, MISSED }

data class StreakResult(val current: Int, val best: Int)

/**
 * Streaks are always calculated from the log, never stored as a counter (except the best-streak
 * floor that survives log pruning). Rules:
 *  - Only days the rule is scheduled count; other days neither extend nor break a streak.
 *  - A scheduled day is DONE when every occurrence that day is DONE.
 *  - Any SKIPPED or MISSED occurrence breaks the day. A past day with an occurrence nobody
 *    acted on counts as missed. Today with work still pending is neutral.
 *  - Snooze leaves the occurrence PENDING, so it never breaks anything.
 *
 * [logs] is keyed by (epochDay, minuteOfDay).
 */
object StreakCalculator {
    private enum class Day { DONE, BROKEN, PENDING }

    fun compute(
        rule: RepeatRule,
        logs: Map<Pair<Long, Int>, Outcome>,
        today: LocalDate,
        nowMinute: Int,
        horizonDays: Int = 400,
    ): StreakResult {
        val minutes = rule.minutesOnDay()
        val first = maxOf(rule.startDate, today.minusDays(horizonDays.toLong()))
        val statuses = ArrayList<Day>()
        var d = first
        while (!d.isAfter(today)) {
            if (rule.occursOn(d)) statuses += dayStatus(d, minutes, logs, today, nowMinute)
            d = d.plusDays(1)
        }
        // Best: longest run of DONE, pending (only today) is neutral.
        var best = 0; var run = 0
        for (s in statuses) when (s) {
            Day.DONE -> { run++; if (run > best) best = run }
            Day.BROKEN -> run = 0
            Day.PENDING -> Unit
        }
        // Current: walk back from the newest scheduled day.
        var current = 0
        for (s in statuses.asReversed()) when (s) {
            Day.DONE -> current++
            Day.PENDING -> Unit
            Day.BROKEN -> break
        }
        return StreakResult(current, best)
    }

    private fun dayStatus(
        d: LocalDate, minutes: List<Int>, logs: Map<Pair<Long, Int>, Outcome>, today: LocalDate, nowMinute: Int,
    ): Day {
        val isToday = d == today
        var done = 0
        for (m in minutes) {
            when (logs[d.toEpochDay() to m]) {
                Outcome.DONE -> done++
                Outcome.SKIPPED, Outcome.MISSED -> return Day.BROKEN
                Outcome.PENDING, null -> if (!isToday) return Day.BROKEN
            }
        }
        if (done == minutes.size) return Day.DONE
        return if (isToday) Day.PENDING else Day.BROKEN
    }

    val milestones = listOf(7, 21, 30, 100)
    fun milestoneFor(streak: Int): Int? = milestones.firstOrNull { it == streak }
}
