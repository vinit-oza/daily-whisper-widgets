package com.echo.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

object WidgetUpdater {
    suspend fun quotes(ctx: Context) { runCatching { QuoteWidget().updateAll(ctx) } }
    suspend fun reminders(ctx: Context) { runCatching { RemindersWidget().updateAll(ctx) } }
}
