package com.echo.app.repo

import android.content.Context
import com.echo.app.alarm.AlarmScheduler
import com.echo.app.alarm.Notifier
import com.echo.app.data.BestStreakEntity
import com.echo.app.data.EchoDatabase
import com.echo.app.data.ReminderEntity
import com.echo.app.data.ReminderLogEntity
import com.echo.app.data.SettingsStore
import com.echo.app.domain.Outcome
import com.echo.app.domain.RepeatRule
import com.echo.app.domain.StreakCalculator
import com.echo.app.domain.StreakResult
import com.echo.app.domain.isStreakable
import com.echo.app.widget.WidgetUpdater
import java.time.LocalDate
import java.time.LocalDateTime

class ReminderRepository(
    private val ctx: Context,
    private val db: EchoDatabase,
    private val settings: SettingsStore,
) {
    private val reminders get() = db.reminders()
    private val logs get() = db.logs()

    fun observeAll() = reminders.observeAll()
    fun observe(id: Long) = reminders.observe(id)
    suspend fun all() = reminders.all()
    suspend fun byId(id: Long) = reminders.byId(id)
    fun observeLogs(id: Long, days: Int = 90) = logs.observeForReminder(id, LocalDate.now().toEpochDay() - days)
    fun observeRecent(limit: Int = 100) = logs.observeRecent(limit)

    suspend fun save(r: ReminderEntity): Long {
        val id = if (r.id == 0L) reminders.insert(r.copy(createdAt = System.currentTimeMillis()))
        else { reminders.update(r); r.id }
        reminders.byId(id)?.let { AlarmScheduler.schedule(ctx, it) }
        WidgetUpdater.reminders(ctx)
        return id
    }

    suspend fun setEnabled(r: ReminderEntity, enabled: Boolean) = save(r.copy(enabled = enabled))

    suspend fun delete(id: Long) {
        AlarmScheduler.cancel(ctx, id); Notifier.cancelReminder(ctx, id)
        reminders.delete(id); logs.deleteFor(id); db.best().delete(id)
        WidgetUpdater.reminders(ctx)
    }

    suspend fun rescheduleAll() {
        reminders.all().forEach { AlarmScheduler.schedule(ctx, it) }
        reconcile()
    }

    /** Opened-but-ignored occurrences become Missed; very old history is dropped (400 days keeps long streaks correct). */
    suspend fun reconcile() {
        val cutoff = LocalDateTime.now().minusHours(3)
        logs.pending().forEach { l ->
            val at = LocalDate.ofEpochDay(l.scheduledEpochDay).atTime(l.scheduledMinute / 60, l.scheduledMinute % 60)
            if (at.isBefore(cutoff)) {
                logs.setOutcome(l.reminderId, l.scheduledEpochDay, l.scheduledMinute, Outcome.MISSED.name, System.currentTimeMillis())
                Notifier.cancelReminder(ctx, l.reminderId)
            }
        }
        logs.prune(LocalDate.now().toEpochDay() - 400)
    }

    suspend fun ensurePending(id: Long, day: Long, minute: Int) {
        logs.insertIgnore(ReminderLogEntity(reminderId = id, scheduledEpochDay = day, scheduledMinute = minute, outcome = Outcome.PENDING.name))
    }

    suspend fun setOutcome(id: Long, day: Long, minute: Int, outcome: Outcome) {
        logs.upsert(
            (logs.find(id, day, minute) ?: ReminderLogEntity(reminderId = id, scheduledEpochDay = day, scheduledMinute = minute, outcome = outcome.name))
                .copy(outcome = outcome.name, actedAt = System.currentTimeMillis()),
        )
        Notifier.cancelReminder(ctx, id)
        WidgetUpdater.reminders(ctx)
    }

    /** Which occurrence does a tap on "Done" mean? The latest one due now that is not finished, else the next one today. */
    suspend fun targetOccurrence(r: ReminderEntity): Pair<Long, Int>? {
        val rule = RepeatRule.from(r)
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        if (rule.type.name == "ONCE") {
            val d = rule.startDate
            return if (!d.isAfter(today)) d.toEpochDay() to rule.minutesOnDay().first() else d.toEpochDay() to rule.minutesOnDay().first()
        }
        if (!rule.occursOn(today)) return null
        val nowMin = now.hour * 60 + now.minute
        val minutes = rule.minutesOnDay()
        val open = minutes.filter {
            val o = logs.find(r.id, today.toEpochDay(), it)?.outcome
            o != Outcome.DONE.name && o != Outcome.SKIPPED.name
        }
        return (open.lastOrNull { it <= nowMin } ?: open.firstOrNull())?.let { today.toEpochDay() to it }
    }

    suspend fun markDone(r: ReminderEntity): Boolean {
        val t = targetOccurrence(r) ?: return false
        setOutcome(r.id, t.first, t.second, Outcome.DONE)
        return true
    }

    suspend fun streak(r: ReminderEntity): StreakResult {
        val rule = RepeatRule.from(r)
        if (!rule.isStreakable()) return StreakResult(0, 0)
        val today = LocalDate.now()
        val rows = logs.forReminder(r.id, today.toEpochDay() - 400)
        val map = rows.associate { (it.scheduledEpochDay to it.scheduledMinute) to runCatching { Outcome.valueOf(it.outcome) }.getOrDefault(Outcome.PENDING) }
        val now = LocalDateTime.now()
        val calc = StreakCalculator.compute(rule, map, today, now.hour * 60 + now.minute)
        val stored = db.best().get(r.id) ?: 0
        val best = maxOf(stored, calc.best, calc.current)
        if (best != stored) db.best().put(BestStreakEntity(r.id, best, System.currentTimeMillis()))
        return StreakResult(calc.current, best)
    }

    /** Outcome per day for the last [days] days (dot calendar): DONE, BROKEN, PENDING, or null when not scheduled. */
    suspend fun dayStates(r: ReminderEntity, days: Int = 28): List<Pair<LocalDate, String?>> {
        val rule = RepeatRule.from(r)
        val today = LocalDate.now()
        val rows = logs.forReminder(r.id, today.toEpochDay() - days)
        val byDay = rows.groupBy { it.scheduledEpochDay }
        val minutes = rule.minutesOnDay()
        return (days - 1 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            if (!rule.occursOn(d)) d to null
            else {
                val l = byDay[d.toEpochDay()].orEmpty().associateBy { it.scheduledMinute }
                val outs = minutes.map { l[it]?.outcome }
                d to when {
                    outs.all { it == Outcome.DONE.name } -> "DONE"
                    outs.any { it == Outcome.SKIPPED.name || it == Outcome.MISSED.name } -> "BROKEN"
                    d == today -> "PENDING"
                    else -> "BROKEN"
                }
            }
        }
    }
}
