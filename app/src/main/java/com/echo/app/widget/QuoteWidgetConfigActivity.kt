package com.echo.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.LaunchedEffect
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.lifecycleScope
import com.echo.app.container
import com.echo.app.data.QuoteEntity
import com.echo.app.domain.Slots
import com.echo.app.ui.GlassSlider
import com.echo.app.ui.Hint
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassToggle
import com.echo.app.ui.components.kindLabels
import com.echo.app.ui.theme.DevanagariFamily
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.EchoTheme
import kotlinx.coroutines.launch

/** Opens when a quote widget is added, and again from the widget's reconfigure option (Android 12+). */
class QuoteWidgetConfigActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        setContent {
            EchoTheme {
                var cfg by remember { mutableStateOf<QuoteWidgetConfig?>(null) }
                var sample by remember { mutableStateOf<QuoteEntity?>(null) }
                LaunchedEffect(Unit) { cfg = WidgetStore.config(this@QuoteWidgetConfigActivity, appWidgetId) }
                // Preview picks a real item for the chosen sources.
                LaunchedEffect(cfg?.kinds, cfg?.languages, cfg?.onlyMine, cfg?.tags, cfg?.pinnedQuoteId) {
                    val c = cfg ?: return@LaunchedEffect
                    val ct = container
                    val pinned = if (c.pinnedQuoteId > 0) ct.quotes.byId(c.pinnedQuoteId) else null
                    sample = pinned ?: ct.picker.pick(c.filter(), Slots.current(0), 0) ?: ct.picker.pick(com.echo.app.data.QuoteFilter(), Slots.current(0), 0)
                }
                // Every change shows on the home screen at once, not only on Save.
                LaunchedEffect(cfg) { cfg?.let { runCatching { WidgetPin.applyOne(this@QuoteWidgetConfigActivity, appWidgetId, it) } } }
                val c = cfg
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Widget settings", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(vertical = 12.dp))
                    if (c == null) return@Column
                    Preview(c, sample)
                    Label("Show")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("Everything", c.kinds.isEmpty() && !c.onlyMine, { cfg = c.copy(kinds = emptySet(), onlyMine = false) })
                        kindLabels.forEach { (k, l) -> GlassChip(l, k in c.kinds, { cfg = c.copy(kinds = if (k in c.kinds) c.kinds - k else c.kinds + k, onlyMine = false) }) }
                        GlassChip("Only my own", c.onlyMine, { cfg = c.copy(onlyMine = !c.onlyMine, kinds = emptySet()) })
                    }
                    Label("Topic")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.echo.app.domain.Moods.libraryTags.sorted().filter { it != "devotion" && it != "loss" }.forEach { t ->
                            GlassChip(t.replaceFirstChar { it.uppercase() }, t in c.tags, { cfg = c.copy(tags = if (t in c.tags) c.tags - t else c.tags + t, pinnedQuoteId = 0) })
                        }
                    }
                    if (c.pinnedQuoteId > 0) {
                        Hint("A quote you picked is pinned to this widget. Tap the widget or clear it here to go back to daily quotes.")
                        GlassButton("Clear pinned quote", { cfg = c.copy(pinnedQuoteId = 0) }, Modifier.fillMaxWidth())
                    } else Hint("Tip: open any quote in Echo and tap \"Show in widget\" to put that exact quote here.")
                    GlassToggle("Show the poet's name", c.showPoet, { cfg = c.copy(showPoet = it) })
                    GlassToggle("Show the meaning when there is room", c.showMeaning, { cfg = c.copy(showMeaning = it) })
                    Label("Font")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuoteWidgetConfig.fonts.forEach { (id, name) -> GlassChip(name, c.font == id, { cfg = c.copy(font = id) }) }
                    }
                    Label("Text size")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        QuoteWidgetConfig.sizeLabels.forEachIndexed { i, l -> GlassChip(l, c.sizeStep == i, { cfg = c.copy(sizeStep = i) }) }
                    }
                    GlassToggle("Bold", c.bold, { cfg = c.copy(bold = it) })
                    GlassToggle("Italic", c.italic, { cfg = c.copy(italic = it) })
                    Label("Alignment")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("Left", !c.centered, { cfg = c.copy(centered = false) })
                        GlassChip("Centre", c.centered, { cfg = c.copy(centered = true) })
                    }
                    Label("Background opacity: ${c.bgOpacity}%")
                    GlassSlider(c.bgOpacity / 100f, { cfg = c.copy(bgOpacity = (it * 100).toInt()) })
                    Label("Changes")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "Like the app", 0 to "Once a day", 1 to "Hourly", 3 to "3 h", 6 to "6 h", 12 to "12 h").forEach { (h, l) ->
                            GlassChip(l, c.intervalHours == h, { cfg = c.copy(intervalHours = h) })
                        }
                    }
                    Hint("Tap the widget to show the next item. The quote time is set in Echo's settings.")
                    GlassButton("Save", {
                        lifecycleScope.launch {
                            WidgetStore.save(this@QuoteWidgetConfigActivity, appWidgetId, c)
                            QuoteWidget().updateAll(this@QuoteWidgetConfigActivity)
                            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                            finish()
                        }
                    }, Modifier.fillMaxWidth(), prominent = true)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)

/** Live preview that mirrors the widget's own styling choices. */
@androidx.compose.runtime.Composable
private fun Preview(c: QuoteWidgetConfig, q: QuoteEntity?) {
    val size = listOf(13f, 15f, 17f, 20f, 24f)[c.sizeStep.coerceIn(0, 4)]
    val family = if (q?.language == "hi" && c.font.startsWith("sans")) DevanagariFamily else FontFamily(android.graphics.Typeface.create(c.font, android.graphics.Typeface.NORMAL))
    val align = if (c.centered) TextAlign.Center else TextAlign.Start
    Box(
        Modifier.fillMaxWidth().background2(c.bgOpacity / 100f).padding(18.dp),
    ) {
        if (q == null) { Text("Add some quotes in Echo", color = EchoColors.White70); return@Box }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (c.centered) androidx.compose.ui.Alignment.CenterHorizontally else androidx.compose.ui.Alignment.Start) {
            Text(
                if (c.hinglish && q.transliteration != null) q.transliteration else q.text,
                fontSize = size.sp, lineHeight = (size * 1.35f).sp, fontFamily = family,
                fontWeight = if (c.bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (c.italic) FontStyle.Italic else FontStyle.Normal,
                textAlign = align, color = Color.White, modifier = Modifier.fillMaxWidth(),
            )
            if (c.showPoet) Text(q.author, fontSize = 12.sp, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.padding(top = 8.dp))
            if (c.showMeaning && !q.meaning.isNullOrBlank()) Text(q.meaning, fontSize = 12.sp, color = Color.White.copy(alpha = 0.55f), textAlign = align, modifier = Modifier.padding(top = 6.dp).fillMaxWidth())
        }
    }
}

private fun Modifier.background2(alpha: Float): Modifier = this
    .clip(RoundedCornerShape(24.dp))
    .background(Color.Black.copy(alpha = alpha))
    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
