package com.echo.app.backup

import android.content.Context
import android.net.Uri
import com.echo.app.alarm.rescheduleEverything
import com.echo.app.container
import com.echo.app.data.BestStreakEntity
import com.echo.app.data.FavouriteEntity
import com.echo.app.data.MoodEntryEntity
import com.echo.app.data.QuoteEntity
import com.echo.app.data.ReminderEntity
import com.echo.app.data.ReminderLogEntity
import com.echo.app.widget.EchoJson
import com.echo.app.widget.WidgetUpdater
import kotlinx.serialization.Serializable

/** Everything personal: my quotes, favourites, reminders, history, best streaks and mood entries. No API key. */
@Serializable
data class BackupFile(
    val version: Int = 1,
    val quotes: List<QuoteEntity> = emptyList(),
    val favourites: List<FavouriteEntity> = emptyList(),
    val moods: List<MoodEntryEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val logs: List<ReminderLogEntity> = emptyList(),
    val best: List<BestStreakEntity> = emptyList(),
)

object Backup {
    suspend fun export(ctx: Context, uri: Uri) {
        val db = ctx.container.db
        val file = BackupFile(
            quotes = db.quotes().allOwn(), favourites = db.favourites().all(), moods = db.moods().all(),
            reminders = db.reminders().all(), logs = db.logs().all(), best = db.best().all(),
        )
        ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(EchoJson.encodeToString(BackupFile.serializer(), file).toByteArray()) }
    }

    /** Replaces my quotes, reminders, history and mood entries with the file's. Built-in library is untouched. */
    suspend fun import(ctx: Context, uri: Uri): String {
        val text = ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        val f = EchoJson.decodeFromString(BackupFile.serializer(), text)
        val db = ctx.container.db
        // clear personal data
        db.reminders().all().forEach { com.echo.app.alarm.AlarmScheduler.cancel(ctx, it.id) }
        val oldOwn = db.quotes().allOwn().map { it.id }.toSet()
        db.favourites().all().filter { it.quoteId in oldOwn }.forEach { db.favourites().remove(it.quoteId) }
        db.quotes().deleteAllOwn(); db.moods().clear(); db.logs().clear(); db.best().clear(); db.reminders().clear()

        val quoteMap = HashMap<Long, Long>()
        f.quotes.forEach { q -> quoteMap[q.id] = db.quotes().insert(q.copy(id = 0, isUserAdded = true)) }
        f.favourites.forEach { fav ->
            val newId = quoteMap[fav.quoteId] ?: fav.quoteId.takeIf { db.quotes().byId(it) != null }
            if (newId != null) db.favourites().add(fav.copy(quoteId = newId))
        }
        f.moods.forEach { db.moods().insert(it.copy(id = 0)) }
        val remMap = HashMap<Long, Long>()
        f.reminders.forEach { r -> remMap[r.id] = db.reminders().insert(r.copy(id = 0)) }
        f.logs.forEach { l -> remMap[l.reminderId]?.let { db.logs().upsert(l.copy(id = 0, reminderId = it)) } }
        f.best.forEach { b -> remMap[b.reminderId]?.let { db.best().put(b.copy(reminderId = it)) } }
        rescheduleEverything(ctx)
        WidgetUpdater.reminders(ctx); WidgetUpdater.quotes(ctx)
        return "Restored ${f.quotes.size} quotes, ${f.reminders.size} reminders and ${f.logs.size} history entries."
    }
}
