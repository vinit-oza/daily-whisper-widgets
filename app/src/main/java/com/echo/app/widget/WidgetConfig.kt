package com.echo.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import com.echo.app.MainActivity
import com.echo.app.R
import com.echo.app.container
import com.echo.app.data.QuoteEntity
import com.echo.app.data.QuoteFilter
import com.echo.app.data.WidgetConfigEntity
import com.echo.app.domain.Slots
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val EchoJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = false }

/** Everything one quote widget remembers. Stored as JSON per appWidgetId. */
@Serializable
data class QuoteWidgetConfig(
    val kinds: Set<String> = emptySet(),
    val languages: Set<String> = emptySet(),
    val onlyMine: Boolean = false,
    val showPoet: Boolean = true,
    val showMeaning: Boolean = true,
    val hinglish: Boolean = false,
    val font: String = "sans-serif-light",
    val sizeStep: Int = 2, // 0..4
    val bold: Boolean = false,
    val italic: Boolean = false,
    val centered: Boolean = false,
    val bgOpacity: Int = 70,
    val intervalHours: Int = -1, // -1 = use the app's setting
    val tags: Set<String> = emptySet(),
    val pinnedQuoteId: Long = 0, // > 0: this exact quote is shown until the widget is tapped
) {
    fun filter() = QuoteFilter(kinds = kinds, languages = languages, onlyMine = onlyMine, tags = tags)

    companion object {
        val fonts = listOf(
            "sans-serif" to "Sans",
            "sans-serif-light" to "Light",
            "sans-serif-medium" to "Medium",
            "sans-serif-condensed" to "Condensed",
            "serif" to "Serif",
            "monospace" to "Mono",
            "cursive" to "Cursive",
        )
        val sizeLabels = listOf("S", "M", "L", "XL", "XXL")
    }
}

data class WidgetQuote(val quote: QuoteEntity?, val favourite: Boolean, val config: QuoteWidgetConfig)

object WidgetStore {
    suspend fun config(ctx: Context, id: Int): QuoteWidgetConfig =
        ctx.container.db.widgets().get(id)?.let { runCatching { EchoJson.decodeFromString<QuoteWidgetConfig>(it.json) }.getOrNull() }
            ?: QuoteWidgetConfig()

    suspend fun save(ctx: Context, id: Int, cfg: QuoteWidgetConfig, offset: Int? = null) {
        val dao = ctx.container.db.widgets()
        val old = dao.get(id)
        dao.put(WidgetConfigEntity(id, EchoJson.encodeToString(QuoteWidgetConfig.serializer(), cfg), offset ?: old?.offset ?: 0))
    }

    suspend fun bumpOffset(ctx: Context, id: Int) {
        val dao = ctx.container.db.widgets()
        val e = dao.get(id) ?: WidgetConfigEntity(id, EchoJson.encodeToString(QuoteWidgetConfig.serializer(), QuoteWidgetConfig()))
        dao.put(e.copy(offset = e.offset + 1))
    }

    suspend fun load(ctx: Context, id: Int): WidgetQuote {
        val c = ctx.container
        val cfg = config(ctx, id)
        val offset = c.db.widgets().get(id)?.offset ?: 0
        if (cfg.pinnedQuoteId > 0) {
            c.quotes.byId(cfg.pinnedQuoteId)?.let { return WidgetQuote(it, c.db.favourites().isFavouriteNow(it.id), cfg) }
        }
        val interval = if (cfg.intervalHours >= 0) cfg.intervalHours else c.settings.get().intervalHours
        val q = c.picker.pick(cfg.filter(), Slots.current(interval), offset)
            ?: c.picker.pick(QuoteFilter(), Slots.current(interval), offset)
        return WidgetQuote(q, q?.let { c.db.favourites().isFavouriteNow(it.id) } ?: false, cfg)
    }
}

/** "Show in widget": makes every Echo quote widget on the home screen show one chosen quote, immediately. */
object WidgetPin {
    private fun widgetIds(ctx: Context): IntArray =
        AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, QuoteWidgetReceiver::class.java))

    /**
     * Pushes a plain RemoteViews straight to the launcher with AppWidgetManager.updateAppWidget so the change is
     * visible at once, then lets Glance redraw the fully styled version a moment later.
     */
    private fun pushNow(ctx: Context, wid: Int, q: QuoteEntity, cfg: QuoteWidgetConfig) {
        val layout = when (cfg.font) {
            "sans-serif" -> R.layout.widget_quote_fast_sans_serif
            "sans-serif-medium" -> R.layout.widget_quote_fast_sans_serif_medium
            "sans-serif-condensed" -> R.layout.widget_quote_fast_sans_serif_condensed
            "serif" -> R.layout.widget_quote_fast_serif
            "monospace" -> R.layout.widget_quote_fast_monospace
            "cursive" -> R.layout.widget_quote_fast_cursive
            else -> R.layout.widget_quote_fast_sans_serif_light
        }
        val rv = RemoteViews(ctx.packageName, layout)
        val body = SpannableString(q.text).apply {
            val style = when { cfg.bold && cfg.italic -> Typeface.BOLD_ITALIC; cfg.bold -> Typeface.BOLD; cfg.italic -> Typeface.ITALIC; else -> Typeface.NORMAL }
            if (style != Typeface.NORMAL) setSpan(StyleSpan(style), 0, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val g = if (cfg.centered) Gravity.CENTER_HORIZONTAL else Gravity.START
        rv.setTextViewText(R.id.fast_text, body)
        rv.setTextViewTextSize(R.id.fast_text, TypedValue.COMPLEX_UNIT_SP, floatArrayOf(13f, 15f, 17f, 20f, 24f)[cfg.sizeStep.coerceIn(0, 4)])
        rv.setInt(R.id.fast_text, "setGravity", g)
        rv.setInt(R.id.fast_author, "setGravity", g)
        rv.setTextViewText(R.id.fast_author, if (cfg.showPoet) (if (q.aiWritten) "Written by AI" else q.author) else "")
        rv.setInt(R.id.fast_bg, "setImageAlpha", (cfg.bgOpacity.coerceIn(0, 100) * 255) / 100)
        val open = PendingIntent.getActivity(
            ctx, wid, Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, "quote/${q.id}")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        rv.setOnClickPendingIntent(R.id.fast_root, open)
        AppWidgetManager.getInstance(ctx).updateAppWidget(wid, rv)
    }

    /** Returns how many widgets were changed (0 means there is no Echo quote widget on the home screen yet). */
    suspend fun pin(ctx: Context, quoteId: Long): Int {
        val ids = widgetIds(ctx)
        if (ids.isEmpty()) return 0
        val q = ctx.container.quotes.byId(quoteId) ?: return 0
        ids.forEach { wid ->
            val cfg = WidgetStore.config(ctx, wid).copy(pinnedQuoteId = quoteId)
            WidgetStore.save(ctx, wid, cfg)
            runCatching { pushNow(ctx, wid, q, cfg) }
        }
        // Styled redraw by Glance, per widget, without waiting for anything else.
        val mgr = androidx.glance.appwidget.GlanceAppWidgetManager(ctx)
        ids.forEach { wid -> runCatching { QuoteWidget().update(ctx, mgr.getGlanceIdBy(wid)) } }
        return ids.size
    }

    /**
     * Applies a change to the look or content of every Echo quote widget and shows it at once: saves the new
     * config, pushes RemoteViews with AppWidgetManager.updateAppWidget, then lets Glance redraw the final version.
     */
    suspend fun edit(ctx: Context, change: (QuoteWidgetConfig) -> QuoteWidgetConfig): Int {
        val ids = widgetIds(ctx)
        val mgr = androidx.glance.appwidget.GlanceAppWidgetManager(ctx)
        ids.forEach { wid ->
            val cfg = change(WidgetStore.config(ctx, wid))
            WidgetStore.save(ctx, wid, cfg)
            runCatching { WidgetStore.load(ctx, wid).quote?.let { pushNow(ctx, wid, it, cfg) } }
            runCatching { QuoteWidget().update(ctx, mgr.getGlanceIdBy(wid)) }
        }
        return ids.size
    }

    /** Same, for one widget (used by the widget's own settings page while you edit). */
    suspend fun applyOne(ctx: Context, wid: Int, cfg: QuoteWidgetConfig) {
        WidgetStore.save(ctx, wid, cfg)
        runCatching { WidgetStore.load(ctx, wid).quote?.let { pushNow(ctx, wid, it, cfg) } }
        runCatching { QuoteWidget().update(ctx, androidx.glance.appwidget.GlanceAppWidgetManager(ctx).getGlanceIdBy(wid)) }
    }

    suspend fun currentConfig(ctx: Context): QuoteWidgetConfig =
        widgetIds(ctx).firstOrNull()?.let { WidgetStore.config(ctx, it) } ?: QuoteWidgetConfig()

    /** Sets the topic of every Echo quote widget (empty set = everything) and clears any pinned quote. */
    suspend fun setTopics(ctx: Context, tags: Set<String>): Int {
        val ids = widgetIds(ctx)
        val mgr = androidx.glance.appwidget.GlanceAppWidgetManager(ctx)
        ids.forEach { wid ->
            WidgetStore.save(ctx, wid, WidgetStore.config(ctx, wid).copy(tags = tags, pinnedQuoteId = 0))
            runCatching { QuoteWidget().update(ctx, mgr.getGlanceIdBy(wid)) }
        }
        return ids.size
    }

    suspend fun currentTopics(ctx: Context): Set<String> =
        widgetIds(ctx).firstOrNull()?.let { WidgetStore.config(ctx, it).tags } ?: emptySet()

    suspend fun unpin(ctx: Context, widgetId: Int) {
        val cfg = WidgetStore.config(ctx, widgetId)
        if (cfg.pinnedQuoteId != 0L) WidgetStore.save(ctx, widgetId, cfg.copy(pinnedQuoteId = 0))
    }

    /** Button handler used by every quote screen. Shows a short message about what happened. */
    suspend fun pinWithMessage(ctx: Context, quoteId: Long) {
        val n = runCatching { pin(ctx, quoteId) }.getOrDefault(-1)
        val msg = when {
            n > 0 -> "Now showing in your widget"
            n == 0 -> "No Echo widget on your home screen yet. Long-press the home screen, open Widgets and add \"Echo quote\"."
            else -> "Could not update the widget"
        }
        android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
    }
}
