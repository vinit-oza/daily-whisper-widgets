package com.echo.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontStyle
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.ColorFilter
import com.echo.app.MainActivity
import com.echo.app.R
import com.echo.app.container
import kotlinx.coroutines.launch

private val SizeS = DpSize(110.dp, 40.dp)
private val SizeM = DpSize(180.dp, 110.dp)
private val SizeL = DpSize(250.dp, 180.dp)
private val SizeXL = DpSize(250.dp, 250.dp)

private val QuoteIdKey = ActionParameters.Key<Long>("quote_id")

class QuoteWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SizeS, SizeM, SizeL, SizeXL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val data = WidgetStore.load(context, appWidgetId)
        provideContent { QuoteContent(data) }
    }
}

class QuoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuoteWidget()

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val pending = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try { appWidgetIds.forEach { context.container.db.widgets().delete(it) } } finally { pending.finish() }
        }
    }
}

class NextQuoteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        WidgetPin.unpin(context, appWidgetId)
        WidgetStore.bumpOffset(context, appWidgetId)
        QuoteWidget().update(context, glanceId)
    }
}

class FavouriteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val qid = parameters[QuoteIdKey] ?: return
        context.container.quotes.toggleFavourite(qid)
        QuoteWidget().update(context, glanceId)
    }
}

private fun sizeSp(step: Int, bucket: Int): Float {
    val base = floatArrayOf(13f, 15f, 17f, 20f, 24f)[step.coerceIn(0, 4)]
    return when (bucket) { 0 -> base * 0.85f; 1 -> base; 2 -> base * 1.12f; else -> base * 1.3f }
}

@Composable
private fun QuoteContent(d: WidgetQuote) {
    val size = LocalSize.current
    val bucket = when {
        size.width < 180.dp || size.height < 80.dp -> 0
        size.height < 150.dp -> 1
        size.height < 220.dp -> 2
        else -> 3
    }
    val cfg = d.config
    val q = d.quote
    val white = ColorProvider(Color.White)
    val soft = ColorProvider(Color.White.copy(alpha = 0.7f))
    val align = if (cfg.centered) TextAlign.Center else TextAlign.Start
    val hAlign = if (cfg.centered) Alignment.Horizontal.CenterHorizontally else Alignment.Horizontal.Start
    val textStyle = TextStyle(
        color = white,
        fontSize = sizeSp(cfg.sizeStep, bucket).sp,
        fontWeight = if (cfg.bold) FontWeight.Bold else FontWeight.Normal,
        fontStyle = if (cfg.italic) FontStyle.Italic else FontStyle.Normal,
        fontFamily = androidx.glance.text.FontFamily(cfg.font),
        textAlign = align,
    )

    // Outer box draws the glass border; the inner box carries the chosen background opacity.
    Box(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_border))
            .clickable(actionRunCallback<NextQuoteAction>()),
    ) {
        Box(
            GlanceModifier.fillMaxSize().padding(1.dp).cornerRadius(24.dp)
                .background(ColorProvider(Color.Black.copy(alpha = cfg.bgOpacity / 100f))),
        ) {
            if (q == null) {
                Text("Add some quotes in Echo", style = textStyle.copy(color = soft), modifier = GlanceModifier.padding(16.dp))
                return@Box
            }
            Column(
                GlanceModifier.fillMaxSize().padding(if (bucket == 0) 10.dp else 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = hAlign,
            ) {
                val body = if (cfg.hinglish && q.transliteration != null) q.transliteration else q.text
                Text(
                    body, style = textStyle,
                    maxLines = when (bucket) { 0 -> 2; 1 -> 4; 2 -> 6; else -> 9 },
                    modifier = GlanceModifier.fillMaxWidth(),
                )
                if (bucket >= 1 && cfg.showPoet) {
                    Spacer(GlanceModifier.height(8.dp))
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (if (q.aiWritten) "Written by AI" else q.author), maxLines = 1,
                            style = TextStyle(color = soft, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = align),
                            modifier = GlanceModifier.defaultWeight().clickable(actionStartActivity(
                                Intent(androidx.glance.LocalContext.current, MainActivity::class.java)
                                    .putExtra(MainActivity.EXTRA_ROUTE, "quote/${q.id}")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                            )),
                        )
                        Image(
                            ImageProvider(if (d.favourite) R.drawable.ic_heart_filled else R.drawable.ic_heart_outline),
                            contentDescription = if (d.favourite) "Remove from favourites" else "Save to favourites",
                            colorFilter = ColorFilter.tint(white),
                            modifier = GlanceModifier.size(32.dp).padding(6.dp)
                                .clickable(actionRunCallback<FavouriteAction>(actionParametersOf(QuoteIdKey to q.id))),
                        )
                    }
                }
                if (bucket >= 2 && cfg.showMeaning && !q.meaning.isNullOrBlank()) {
                    Spacer(GlanceModifier.height(6.dp))
                    Text(q.meaning, maxLines = if (bucket == 2) 3 else 6,
                        style = TextStyle(color = ColorProvider(Color.White.copy(alpha = 0.55f)), fontSize = 12.sp, textAlign = align),
                        modifier = GlanceModifier.fillMaxWidth())
                }
            }
        }
    }
}
