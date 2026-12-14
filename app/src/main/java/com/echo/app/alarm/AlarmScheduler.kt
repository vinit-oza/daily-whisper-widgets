package com.echo.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.echo.app.MainActivity
import com.echo.app.data.ReminderEntity
import com.echo.app.domain.RepeatRule
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object AlarmScheduler {
    const val ACTION_FIRE = "com.echo.app.FIRE"
    const val EXTRA_SNOOZED = "snoozed"

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun exactAlarmSettingsIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 31)
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun canFullScreen(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || ctx.getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent()

    fun fullScreenSettingsIntent(ctx: Context): Intent =
        if (Build.VERSION.SDK_INT >= 34)
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${ctx.packageName}"))
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    private fun pending(ctx: Context, id: Long, snooze: Boolean, day: Long, minute: Int): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE)
            .setData(Uri.parse("echo://alarm/$id/${if (snooze) "snooze" else "next"}"))
            .putExtra(Notifier.EXTRA_ID, id).putExtra(Notifier.EXTRA_DAY, day).putExtra(Notifier.EXTRA_MIN, minute)
            .putExtra(EXTRA_SNOOZED, snooze)
        return PendingIntent.getBroadcast(ctx, (id * 2 + if (snooze) 1 else 0).toInt(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun cancel(ctx: Context, id: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pending(ctx, id, false, 0, 0)); am.cancel(pending(ctx, id, true, 0, 0))
    }

    /** Next firing of a repeating reminder. */
    fun schedule(ctx: Context, r: ReminderEntity) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(pending(ctx, r.id, false, 0, 0))
        if (!r.enabled) return
        val next = RepeatRule.from(r).nextAfter(LocalDateTime.now()) ?: return
        set(ctx, am, r, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
            pending(ctx, r.id, false, next.toLocalDate().toEpochDay(), next.hour * 60 + next.minute))
    }

    fun scheduleSnooze(ctx: Context, r: ReminderEntity, day: Long, minute: Int, minutes: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        set(ctx, am, r, System.currentTimeMillis() + minutes * 60_000L, pending(ctx, r.id, true, day, minute))
    }

    private fun set(ctx: Context, am: AlarmManager, r: ReminderEntity, atMillis: Long, pi: PendingIntent) {
        val show = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        try {
            when {
                !canExact(ctx) -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
                r.mode == "ALARM" -> am.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), pi)
                else -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, pi)
        }
    }

    fun nextFiring(r: ReminderEntity): LocalDateTime? = if (!r.enabled) null else RepeatRule.from(r).nextAfter(LocalDateTime.now())

    // ---- Mood nudge (inexact is fine) ----
    private fun nudgePending(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 77, Intent(ctx, NudgeReceiver::class.java).setAction("com.echo.app.NUDGE").setData(Uri.parse("echo://nudge")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun scheduleNudge(ctx: Context, enabled: Boolean, minuteOfDay: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        am.cancel(nudgePending(ctx))
        if (!enabled) return
        var t = LocalDate.now().atTime(minuteOfDay / 60, minuteOfDay % 60)
        if (!t.isAfter(LocalDateTime.now())) t = t.plusDays(1)
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), nudgePending(ctx))
    }
}
