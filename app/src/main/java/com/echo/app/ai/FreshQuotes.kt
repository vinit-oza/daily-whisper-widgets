package com.echo.app.ai

import android.content.Context
import com.echo.app.container
import com.echo.app.data.QuoteEntity
import java.time.LocalDate

/**
 * Adds a few new quotes to the library once a day, using the person's own AI setup (their key, stored on the phone).
 * Nothing is added when AI is off or fails; the library then simply keeps cycling through what it has.
 */
object FreshQuotes {
    private const val PREFS = "echo_fresh"
    private val themes = listOf("courage", "hope", "calm", "discipline", "focus", "patience", "gratitude", "wisdom", "starting again", "resilience", "kindness", "success")

    fun doneToday(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("day", -1) == LocalDate.now().toEpochDay()

    /** Returns the number added, or -1 when AI is not ready, or -2 when the call failed (see ai.lastError). */
    suspend fun topUp(ctx: Context, force: Boolean = false, count: Int = 3): Int {
        val c = ctx.container
        if (!force && doneToday(ctx)) return 0
        if (!c.ai.ready()) return -1
        val theme = themes[(LocalDate.now().toEpochDay() % themes.size).toInt()]
        val recent = c.db.quotes().recentAiTexts()
        val items = c.ai.suggest("short motivational quotes about $theme, a mix of well-known and original lines", count, recent) ?: return -2
        var added = 0
        items.forEach { s ->
            if (s.text in recent) return@forEach
            c.quotes.save(QuoteEntity(
                text = s.text, author = s.author, language = "en", kind = "ai", tags = ",$theme,",
                aiWritten = s.author == "Written by AI", source = "Daily AI addition", licenseNote = "AI suggestion, not verified",
            ))
            added++
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("day", LocalDate.now().toEpochDay()).apply()
        return added
    }
}
