package com.echo.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.echo.app.container
import com.echo.app.domain.Outcome
import com.echo.app.work.RefreshScheduler
import com.echo.app.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Runs [block] off the main thread and keeps the receiver alive until it finishes. */
fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.Default).launch {
        try { block() } catch (_: Throwable) { } finally { pending.finish() }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async {
        val id = intent.getLongExtra(Notifier.EXTRA_ID, -1)
        val day = intent.getLongExtra(Notifier.EXTRA_DAY, 0)
        val minute = intent.getIntExtra(Notifier.EXTRA_MIN, 0)
        val snoozed = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZED, false)
        val c = context.container
        val r = c.reminders.byId(id) ?: return@async
        val s = c.settings.get()
        if (!snoozed) {
            c.reminders.reconcile()
            c.reminders.ensurePending(id, day, minute)
        }
        val snoozeMin = if (r.snoozeMinutes > 0) r.snoozeMinutes else s.defaultSnooze
        Notifier.postReminder(context, r, day, minute, snoozeMin)
        if (!snoozed) AlarmScheduler.schedule(context, r) // line up the next one
        WidgetUpdater.reminders(context)
    }
}

class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async {
        ReminderActions.handle(
            context, intent.action ?: return@async,
            intent.getLongExtra(Notifier.EXTRA_ID, -1), intent.getLongExtra(Notifier.EXTRA_DAY, 0),
            intent.getIntExtra(Notifier.EXTRA_MIN, 0), intent.getIntExtra(Notifier.EXTRA_SNOOZE, 10),
        )
    }
}

object ReminderActions {
    suspend fun handle(ctx: Context, action: String, id: Long, day: Long, minute: Int, snoozeMin: Int) {
        val c = ctx.container
        val r = c.reminders.byId(id) ?: return
        when (action) {
            Notifier.ACTION_DONE -> c.reminders.setOutcome(id, day, minute, Outcome.DONE)
            Notifier.ACTION_SKIP -> c.reminders.setOutcome(id, day, minute, Outcome.SKIPPED)
            Notifier.ACTION_SNOOZE -> {
                Notifier.cancelReminder(ctx, id)
                AlarmScheduler.scheduleSnooze(ctx, r, day, minute, snoozeMin)
            }
        }
    }
}

/** Reschedules everything after a reboot, app update, clock change, time zone change or exact-alarm permission change. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async { rescheduleEverything(context) }
}

suspend fun rescheduleEverything(context: Context) {
    val c = context.container
    c.reminders.rescheduleAll()
    val s = c.settings.get()
    AlarmScheduler.scheduleNudge(context, s.nudgeOn, s.nudgeTimeMin)
    RefreshScheduler.schedule(context, s)
}

class NudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async {
        val s = context.container.settings.get()
        if (s.nudgeOn) Notifier.postNudge(context)
        AlarmScheduler.scheduleNudge(context, s.nudgeOn, s.nudgeTimeMin)
    }
}

class QuoteActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = async {
        val c = context.container
        when (intent.action) {
            "SAVE" -> {
                val id = intent.getLongExtra(Notifier.EXTRA_QUOTE, -1)
                if (id > 0 && !c.db.favourites().isFavouriteNow(id)) c.quotes.toggleFavourite(id)
                c.quotes.byId(id)?.let { Notifier.postQuoteOfDay(context, it) }
            }
            "NEXT" -> {
                c.quotes.today(next = true)?.let { Notifier.postQuoteOfDay(context, it) }
                WidgetUpdater.quotes(context)
            }
        }
    }
}
