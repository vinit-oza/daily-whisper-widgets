package com.echo.app.data

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface QuoteDao {
    @Query("SELECT * FROM quotes WHERE kind = 'ai' ORDER BY id DESC")
    fun observeAi(): kotlinx.coroutines.flow.Flow<List<QuoteEntity>>

    @Query("SELECT text FROM quotes WHERE isUserAdded = 1 ORDER BY id DESC LIMIT 30")
    suspend fun recentAiTexts(): List<String>

    @RawQuery(observedEntities = [QuoteEntity::class, FavouriteEntity::class])
    fun paging(query: SupportSQLiteQuery): PagingSource<Int, QuoteEntity>

    @RawQuery(observedEntities = [QuoteEntity::class])
    suspend fun list(query: SupportSQLiteQuery): List<QuoteEntity>

    @RawQuery
    suspend fun count(query: SupportSQLiteQuery): Int

    @Query("SELECT * FROM quotes WHERE id = :id")
    suspend fun byId(id: Long): QuoteEntity?

    @Query("SELECT * FROM quotes WHERE id = :id")
    fun observe(id: Long): Flow<QuoteEntity?>

    @Query("SELECT DISTINCT author FROM quotes ORDER BY author")
    suspend fun authors(): List<String>

    @Query("SELECT COUNT(*) FROM quotes")
    suspend fun total(): Int

    @Insert suspend fun insert(q: QuoteEntity): Long
    @Update suspend fun update(q: QuoteEntity)
    @Query("DELETE FROM quotes WHERE id = :id AND isUserAdded = 1") suspend fun deleteOwn(id: Long)
    @Query("SELECT * FROM quotes WHERE isUserAdded = 1") suspend fun allOwn(): List<QuoteEntity>
    @Query("DELETE FROM quotes WHERE isUserAdded = 1") suspend fun deleteAllOwn()
}

@Dao
interface FavouriteDao {
    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE quoteId = :id)")
    fun isFavourite(id: Long): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE quoteId = :id)")
    suspend fun isFavouriteNow(id: Long): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun add(f: FavouriteEntity)
    @Query("DELETE FROM favourites WHERE quoteId = :id") suspend fun remove(id: Long)
    @Query("SELECT * FROM favourites") suspend fun all(): List<FavouriteEntity>
    @Query("DELETE FROM favourites") suspend fun clear()
}

@Dao
interface MoodDao {
    @Insert suspend fun insert(e: MoodEntryEntity): Long

    /** One row per day with the most recent mood of that day. */
    @Query("SELECT * FROM mood_entries WHERE epochDay >= :fromDay ORDER BY epochDay, id")
    fun since(fromDay: Long): Flow<List<MoodEntryEntity>>

    @Query("SELECT * FROM mood_entries ORDER BY id") suspend fun all(): List<MoodEntryEntity>
    @Query("DELETE FROM mood_entries") suspend fun clear()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY hour, minute, id")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY hour, minute, id") suspend fun all(): List<ReminderEntity>
    @Query("SELECT * FROM reminders WHERE id = :id") suspend fun byId(id: Long): ReminderEntity?
    @Query("SELECT * FROM reminders WHERE id = :id") fun observe(id: Long): Flow<ReminderEntity?>
    @Insert suspend fun insert(r: ReminderEntity): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(r: ReminderEntity): Long
    @Update suspend fun update(r: ReminderEntity)
    @Query("DELETE FROM reminders WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM reminders") suspend fun clear()
}

@Dao
interface LogDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertIgnore(l: ReminderLogEntity): Long

    @Query("SELECT * FROM reminder_logs WHERE reminderId = :id AND scheduledEpochDay = :day AND scheduledMinute = :minute")
    suspend fun find(id: Long, day: Long, minute: Int): ReminderLogEntity?

    @Query("UPDATE reminder_logs SET outcome = :outcome, actedAt = :at WHERE reminderId = :id AND scheduledEpochDay = :day AND scheduledMinute = :minute")
    suspend fun setOutcome(id: Long, day: Long, minute: Int, outcome: String, at: Long): Int

    @Query("SELECT * FROM reminder_logs WHERE reminderId = :id AND scheduledEpochDay >= :fromDay ORDER BY scheduledEpochDay, scheduledMinute")
    suspend fun forReminder(id: Long, fromDay: Long): List<ReminderLogEntity>

    @Query("SELECT * FROM reminder_logs WHERE reminderId = :id AND scheduledEpochDay >= :fromDay ORDER BY scheduledEpochDay, scheduledMinute")
    fun observeForReminder(id: Long, fromDay: Long): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs ORDER BY scheduledEpochDay DESC, scheduledMinute DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<ReminderLogEntity>>

    @Query("SELECT * FROM reminder_logs WHERE outcome = 'PENDING'") suspend fun pending(): List<ReminderLogEntity>
    @Query("SELECT * FROM reminder_logs ORDER BY id") suspend fun all(): List<ReminderLogEntity>
    @Query("DELETE FROM reminder_logs WHERE scheduledEpochDay < :beforeDay") suspend fun prune(beforeDay: Long)
    @Query("DELETE FROM reminder_logs WHERE reminderId = :id") suspend fun deleteFor(id: Long)
    @Query("DELETE FROM reminder_logs") suspend fun clear()
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(l: ReminderLogEntity)
}

@Dao
interface BestDao {
    @Query("SELECT best FROM best_streaks WHERE reminderId = :id") suspend fun get(id: Long): Int?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(b: BestStreakEntity)
    @Query("SELECT * FROM best_streaks") suspend fun all(): List<BestStreakEntity>
    @Query("DELETE FROM best_streaks WHERE reminderId = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM best_streaks") suspend fun clear()
}

@Dao
interface WidgetDao {
    @Query("SELECT * FROM widget_configs WHERE appWidgetId = :id") suspend fun get(id: Int): WidgetConfigEntity?
    @Query("SELECT * FROM widget_configs") suspend fun all(): List<WidgetConfigEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(c: WidgetConfigEntity)
    @Query("DELETE FROM widget_configs WHERE appWidgetId = :id") suspend fun delete(id: Int)
}
