package com.echo.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/** kind: motivation | shayari | poem | doha. tags: ",hope,courage," (comma wrapped for LIKE). */
@Serializable
@Entity(tableName = "quotes", indices = [Index("language"), Index("kind"), Index("author")])
data class QuoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val transliteration: String? = null,
    val meaning: String? = null,
    val author: String,
    val language: String, // en | hi
    val kind: String,
    val tags: String = ",",
    val source: String? = null,
    val licenseNote: String? = null,
    val confidence: String? = null,
    val isUserAdded: Boolean = false,
    val aiWritten: Boolean = false,
    val createdAt: Long = 0,
)

@Serializable
@Entity(tableName = "favourites")
data class FavouriteEntity(@PrimaryKey val quoteId: Long, val savedAt: Long)

@Serializable
@Entity(tableName = "mood_entries", indices = [Index("epochDay")])
data class MoodEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val mood: String,
    val note: String? = null,
    val createdAt: Long,
)

@Serializable
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val note: String = "",
    val hour: Int,
    val minute: Int,
    val startEpochDay: Long,
    val repeatType: String, // RepeatType name
    val daysMask: Int = 0, // bit0 = Monday ... bit6 = Sunday
    val intervalHours: Int = 4,
    val windowStartMin: Int = 8 * 60,
    val windowEndMin: Int = 22 * 60,
    val dayOfMonth: Int = 1,
    val mode: String = "ALARM", // ALARM | POPUP | GENTLE
    val soundUri: String = "", // "" default alarm tone, "silent", or a content/ringtone uri
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 0, // 0 = use default from settings
    val enabled: Boolean = true,
    val exactWarning: Boolean = false,
    val createdAt: Long = 0,
)

@Serializable
@Entity(
    tableName = "reminder_logs",
    indices = [Index(value = ["reminderId", "scheduledEpochDay", "scheduledMinute"], unique = true)],
)
data class ReminderLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reminderId: Long,
    val scheduledEpochDay: Long,
    val scheduledMinute: Int,
    val outcome: String, // PENDING | DONE | SKIPPED | MISSED
    val actedAt: Long = 0,
)

@Serializable
@Entity(tableName = "best_streaks")
data class BestStreakEntity(@PrimaryKey val reminderId: Long, val best: Int, val updatedAt: Long)

@Serializable
@Entity(tableName = "widget_configs")
data class WidgetConfigEntity(
    @PrimaryKey val appWidgetId: Int,
    val json: String,
    val offset: Int = 0,
)
