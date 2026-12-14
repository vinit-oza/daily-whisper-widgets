package com.echo.app

import android.content.Context
import com.echo.app.data.EchoDatabase
import com.echo.app.data.SettingsStore
import com.echo.app.domain.DailyPicker
import com.echo.app.ai.AiRepository
import com.echo.app.repo.MoodRepository
import com.echo.app.repo.QuoteRepository
import com.echo.app.repo.ReminderRepository

/** Manual dependency injection: one place that builds the long-lived objects. */
class AppContainer(val context: Context) {
    val db: EchoDatabase by lazy { EchoDatabase.create(context) }
    val settings = SettingsStore(context)
    val picker by lazy { DailyPicker(db.quotes()) }
    val quotes by lazy { QuoteRepository(db, settings, picker) }
    val moods by lazy { MoodRepository(db) }
    val ai by lazy { AiRepository(settings) }
    val reminders by lazy { ReminderRepository(context, db, settings) }
}
