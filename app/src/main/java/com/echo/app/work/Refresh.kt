package com.echo.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.echo.app.alarm.Notifier
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.data.toDailyFilter
import com.echo.app.domain.Slots
import com.echo.app.lockscreen.WallpaperApplier
import com.echo.app.widget.WidgetUpdater
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** One job refreshes widgets, lock wallpaper and quote notifications together, then queues the next one. */
object RefreshScheduler {
    private const val NAME = "echo_refresh"

    fun nextRun(s: AppSettings, now: LocalDateTime = LocalDateTime.now()): LocalDateTime {
        val base = LocalDate.now().atTime(s.quoteTimeMin / 60, s.quoteTimeMin % 60)
        val step = if (s.intervalHours in 1..23) s.intervalHours.toLong() else 24L
        var t = base
        while (t.isAfter(now.minusMinutes(0))) t = t.minusHours(step) // walk back below now
        while (!t.isAfter(now)) t = t.plusHours(step)
        return t
    }

    fun schedule(ctx: Context, s: AppSettings) {
        val delay = Duration.between(LocalDateTime.now(), nextRun(s)).toMillis().coerceAtLeast(60_000)
        val req = OneTimeWorkRequestBuilder<RefreshWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, req)
    }
}

class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = applicationContext.container
        val s = c.settings.get()
        runCatching { com.echo.app.ai.FreshQuotes.topUp(applicationContext) }
        refreshNow(applicationContext, resetOffsets = true)
        RefreshScheduler.schedule(applicationContext, s)
        return Result.success()
    }
}

/** Updates everything that shows "today's quote". Safe to call any time (also after settings change). */
suspend fun refreshNow(ctx: Context, resetOffsets: Boolean = false) {
    val c = ctx.container
    if (resetOffsets) c.settings.update { it.copy(globalOffset = 0, globalOffsetDay = LocalDate.now().toEpochDay()) }
    val s = c.settings.get()
    if (resetOffsets) c.db.widgets().all().forEach { c.db.widgets().put(it.copy(offset = 0)) }
    val q = c.picker.pick(s.toDailyFilter(), Slots.current(s.intervalHours), if (resetOffsets) 0 else s.globalOffset)
    if (q != null) {
        if (s.lockNotifOn) Notifier.postLockQuote(ctx, q) else Notifier.cancelLockQuote(ctx)
        if (s.qotdOn) Notifier.postQuoteOfDay(ctx, q) else Notifier.cancelQuoteOfDay(ctx)
        if (s.wallpaperOn) WallpaperApplier.applyQuote(ctx, q, s)
    }
    WidgetUpdater.quotes(ctx)
}
