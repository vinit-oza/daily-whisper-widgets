package com.echo.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        QuoteEntity::class, FavouriteEntity::class, MoodEntryEntity::class, ReminderEntity::class,
        ReminderLogEntity::class, BestStreakEntity::class, WidgetConfigEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class EchoDatabase : RoomDatabase() {
    abstract fun quotes(): QuoteDao
    abstract fun favourites(): FavouriteDao
    abstract fun moods(): MoodDao
    abstract fun reminders(): ReminderDao
    abstract fun logs(): LogDao
    abstract fun best(): BestDao
    abstract fun widgets(): WidgetDao

    companion object {
        /** v2: the library keeps only English motivation. Removes shayari, poems, dohe and Hindi built-ins. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DELETE FROM quotes WHERE isUserAdded = 0 AND (kind <> 'motivation' OR language <> 'en')")
                db.execSQL("DELETE FROM favourites WHERE quoteId NOT IN (SELECT id FROM quotes)")
            }
        }

        /** The library ships inside the APK as a ready-made database (built by tools/build_db.py). */
        fun create(context: Context): EchoDatabase =
            Room.databaseBuilder(context.applicationContext, EchoDatabase::class.java, "echo.db")
                .createFromAsset("databases/library.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
