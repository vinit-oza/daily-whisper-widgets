package com.echo.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.echo.app.MainActivity
import com.echo.app.R
import com.echo.app.data.QuoteEntity
import com.echo.app.data.ReminderEntity

object Notifier {
    const val CH_ALARM = "alarm_reminders"
    const val CH_GENTLE = "gentle_reminders"
    const val CH_POPUP = "popup_reminders"
    const val EXTRA_POPUP = "popup"
    const val CH_QOTD = "quote_of_day"
    const val CH_LOCK = "lock_quote"
    const val CH_NUDGE = "mood_nudge"

    const val ID_QOTD = 9001
    const val ID_LOCK = 9002
    const val ID_NUDGE = 9003

    fun reminderNotificationId(reminderId: Long) = 10_000 + reminderId.toInt()

    fun createStaticChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val alarmAttrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        nm.createNotificationChannel(
            NotificationChannel(CH_ALARM, "Alarm reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders that ring like an alarm until you act"
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAttrs)
                enableVibration(true); vibrationPattern = longArrayOf(0, 600, 400, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_GENTLE, "Gentle reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Reminders as a normal notification"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_POPUP, "Pop-up reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminders that pop up on screen once, with a short sound, then wait quietly"
                enableVibration(true); vibrationPattern = longArrayOf(0, 300, 200, 300)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_QOTD, "Quote of the day", NotificationManager.IMPORTANCE_LOW).apply {
                description = "A gentle daily quote with Save, Share and Next"
                lockscreenVisibility = Notification.VISIBILITY_PRIVATE
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_LOCK, "Lock screen quote", NotificationManager.IMPORTANCE_LOW).apply {
                description = "A quiet notification with today's quote, visible on the lock screen"
                setSound(null, null); enableVibration(false); setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_NUDGE, "Mood check-in", NotificationManager.IMPORTANCE_LOW).apply {
                description = "An optional daily nudge to check in with your mood"
            },
        )
    }

    /** Sound and vibration are fixed per channel on Android 8+, so custom ones get their own channel. */
    fun reminderChannel(ctx: Context, r: ReminderEntity): String {
        val alarm = r.mode == "ALARM"
        val popup = r.mode == "POPUP"
        val basic = if (alarm) CH_ALARM else if (popup) CH_POPUP else CH_GENTLE
        if (r.soundUri.isEmpty() && r.vibrate) return basic
        if (Build.VERSION.SDK_INT < 26) return basic
        val id = "r_${r.mode}_${if (r.vibrate) "v" else "n"}_${r.soundUri.hashCode().toUInt().toString(16)}"
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(id) != null) return id
        val attrs = AudioAttributes.Builder()
            .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val sound: Uri? = when (r.soundUri) {
            "silent" -> null
            "" -> RingtoneManager.getDefaultUri(if (alarm) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION)
            else -> Uri.parse(r.soundUri)
        }
        nm.createNotificationChannel(
            NotificationChannel(id, if (alarm) "Alarm (custom)" else if (popup) "Pop-up (custom)" else "Gentle (custom)",
                if (alarm || popup) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(sound, attrs)
                enableVibration(r.vibrate)
                if (r.vibrate) vibrationPattern = longArrayOf(0, 600, 400, 600)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        return id
    }

    fun canPost(ctx: Context) = NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun immutable() = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    private fun openApp(ctx: Context, requestCode: Int, route: String? = null): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        route?.let { i.putExtra(MainActivity.EXTRA_ROUTE, it) }
        return PendingIntent.getActivity(ctx, requestCode, i, immutable())
    }

    fun postReminder(ctx: Context, r: ReminderEntity, day: Long, minute: Int, snoozeMin: Int) {
        if (!canPost(ctx)) return
        val alarm = r.mode == "ALARM"
        val popup = r.mode == "POPUP"
        val channel = reminderChannel(ctx, r)
        val rc = r.id.toInt() * 4
        fun action(kind: String, code: Int, extra: Int = 0) = PendingIntent.getBroadcast(
            ctx, rc + code,
            Intent(ctx, ReminderActionReceiver::class.java).setAction(kind)
                .setData(Uri.parse("echo://action/${r.id}/$kind"))
                .putExtra(EXTRA_ID, r.id).putExtra(EXTRA_DAY, day).putExtra(EXTRA_MIN, minute).putExtra(EXTRA_SNOOZE, extra),
            immutable(),
        )
        val b = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(R.drawable.ic_stat_echo)
            .setContentTitle(if (popup) "It's time: ${r.title}" else r.title)
            .setContentText(r.note.ifBlank { if (popup) r.title else "Time for your reminder" })
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.note.ifBlank { if (popup) "It's time for ${r.title}" else "Time for your reminder" }))
            .setCategory(if (alarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(if (alarm) NotificationCompat.PRIORITY_MAX else if (popup) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp(ctx, rc, "reminder/${r.id}"))
            .setAutoCancel(!alarm)
            .setOngoing(alarm)
            .addAction(0, "Done", action(ACTION_DONE, 1))
            .addAction(0, "Snooze $snoozeMin min", action(ACTION_SNOOZE, 2, snoozeMin))
            .addAction(0, "Skip", action(ACTION_SKIP, 3))
        if (Build.VERSION.SDK_INT < 26) {
            val sound = when (r.soundUri) {
                "silent" -> null
                "" -> RingtoneManager.getDefaultUri(if (alarm) RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION)
                else -> Uri.parse(r.soundUri)
            }
            if (sound != null) b.setSound(sound, if (alarm) android.media.AudioManager.STREAM_ALARM else android.media.AudioManager.STREAM_NOTIFICATION)
            if (r.vibrate) b.setVibrate(longArrayOf(0, 600, 400, 600))
        }
        if ((alarm || popup) && Build.VERSION.SDK_INT >= 34 && !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
            // No full screen page allowed: the heads-up notification below still shows.
        } else if (alarm || popup) {
            val full = PendingIntent.getActivity(
                ctx, rc,
                Intent(ctx, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
                    .putExtra(EXTRA_ID, r.id).putExtra(EXTRA_DAY, day).putExtra(EXTRA_MIN, minute).putExtra(EXTRA_POPUP, popup),
                immutable(),
            )
            b.setFullScreenIntent(full, true)
        }
        val n = b.build()
        if (alarm) n.flags = n.flags or Notification.FLAG_INSISTENT
        runCatching { NotificationManagerCompat.from(ctx).notify(reminderNotificationId(r.id), n) }
    }

    fun cancelReminder(ctx: Context, id: Long) {
        NotificationManagerCompat.from(ctx).cancel(reminderNotificationId(id))
    }

    private fun quoteText(q: QuoteEntity) = q.text
    private fun byline(q: QuoteEntity) = if (q.aiWritten) "Written by AI" else q.author

    fun postQuoteOfDay(ctx: Context, q: QuoteEntity) {
        if (!canPost(ctx)) return
        fun act(kind: String, code: Int) = PendingIntent.getBroadcast(
            ctx, 100 + code,
            Intent(ctx, QuoteActionReceiver::class.java).setAction(kind).setData(Uri.parse("echo://qotd/$kind")).putExtra(EXTRA_QUOTE, q.id),
            immutable(),
        )
        val share = PendingIntent.getActivity(
            ctx, 104, Intent(ctx, ShareActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(EXTRA_QUOTE, q.id).setData(Uri.parse("echo://share/${q.id}")),
            immutable(),
        )
        val n = NotificationCompat.Builder(ctx, CH_QOTD)
            .setSmallIcon(R.drawable.ic_stat_echo)
            .setContentTitle("Quote of the day")
            .setContentText(quoteText(q))
            .setSubText(byline(q))
            .setStyle(NotificationCompat.BigTextStyle().bigText(quoteText(q) + "\n— " + byline(q)))
            .setContentIntent(openApp(ctx, 105))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Save", act("SAVE", 1))
            .addAction(0, "Share", share)
            .addAction(0, "Next", act("NEXT", 3))
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_QOTD, n) }
    }

    fun postLockQuote(ctx: Context, q: QuoteEntity) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, CH_LOCK)
            .setSmallIcon(R.drawable.ic_stat_echo)
            .setContentTitle(byline(q))
            .setContentText(quoteText(q))
            .setStyle(NotificationCompat.BigTextStyle().bigText(quoteText(q)))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true).setSilent(true)
            .setContentIntent(openApp(ctx, 106))
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_LOCK, n) }
    }

    fun cancelLockQuote(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID_LOCK)
    fun cancelQuoteOfDay(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID_QOTD)

    fun postNudge(ctx: Context) {
        if (!canPost(ctx)) return
        val n = NotificationCompat.Builder(ctx, CH_NUDGE)
            .setSmallIcon(R.drawable.ic_stat_echo)
            .setContentTitle("How are you feeling?")
            .setContentText("Take a moment to check in.")
            .setContentIntent(openApp(ctx, 107, "today"))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(ctx).notify(ID_NUDGE, n) }
    }

    const val ACTION_DONE = "com.echo.app.DONE"
    const val ACTION_SKIP = "com.echo.app.SKIP"
    const val ACTION_SNOOZE = "com.echo.app.SNOOZE"
    const val EXTRA_ID = "reminder_id"
    const val EXTRA_DAY = "day"
    const val EXTRA_MIN = "minute"
    const val EXTRA_SNOOZE = "snooze_min"
    const val EXTRA_QUOTE = "quote_id"
}
