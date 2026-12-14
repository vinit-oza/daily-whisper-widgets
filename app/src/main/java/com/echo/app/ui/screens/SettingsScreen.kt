package com.echo.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import com.echo.app.widget.WidgetPin
import com.echo.app.ui.GlassSlider
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.echo.app.R
import com.echo.app.alarm.AlarmScheduler
import com.echo.app.alarm.Notifier
import com.echo.app.backup.Backup
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.lockscreen.WallpaperApplier
import com.echo.app.ui.Hint
import com.echo.app.ui.SectionTitle
import com.echo.app.ui.TimeDialog
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassTextField
import com.echo.app.ui.components.GlassToggle
import com.echo.app.ui.fmtTime
import com.echo.app.ui.theme.EchoColors
import com.echo.app.work.RefreshScheduler
import com.echo.app.work.refreshNow
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
/** A labelled group: small heading above one glass card, consistent spacing inside. */
@Composable
private fun Section(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelMedium, color = EchoColors.White40, modifier = Modifier.padding(start = 4.dp))
        GlassCard { Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
    }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onReliable: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val scope = rememberCoroutineScope()
    val s by c.settings.flow.collectAsState(AppSettings())
    var timePick by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var keyText by remember { mutableStateOf("") }
    var hasKey by remember { mutableStateOf(false) }
    var confirmMood by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var showAdvanced by remember { mutableStateOf(false) }
    var widgetTopics by remember { mutableStateOf(emptySet<String>()) }
    var widgetCount by remember { mutableStateOf(-1) }
    var wCfg by remember { mutableStateOf(com.echo.app.widget.QuoteWidgetConfig()) }
    LaunchedEffect(Unit) {
        widgetTopics = com.echo.app.widget.WidgetPin.currentTopics(ctx)
        wCfg = com.echo.app.widget.WidgetPin.currentConfig(ctx)
        widgetCount = android.appwidget.AppWidgetManager.getInstance(ctx)
            .getAppWidgetIds(android.content.ComponentName(ctx, com.echo.app.widget.QuoteWidgetReceiver::class.java)).size
    }

    LaunchedEffect(Unit) { hasKey = c.ai.hasKey() }
    // Results (key saved, test result, backup done...) also pop up as a message, because the card at the top may be scrolled out of view.
    LaunchedEffect(message) { message?.let { android.widget.Toast.makeText(ctx, it, android.widget.Toast.LENGTH_LONG).show() } }

    fun change(block: (AppSettings) -> AppSettings, after: suspend (AppSettings) -> Unit = {}) {
        scope.launch { c.settings.update(block); after(c.settings.get()) }
    }
    fun rescheduleRefresh() = scope.launch { RefreshScheduler.schedule(ctx, c.settings.get()); refreshNow(ctx) }

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun needNotifications() { if (Build.VERSION.SDK_INT >= 33 && !Notifier.canPost(ctx)) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch { message = runCatching { Backup.export(ctx, uri); "Saved your backup." }.getOrElse { "Could not save the backup." } }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> pendingImport = uri }

    ScreenFrame(
        title = stringResource(R.string.settings), bottomInset = false,
        action = { RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack) },
    ) {
        message?.let { GlassCard { Text(it, style = MaterialTheme.typography.bodyMedium) } }

        // ---- Quotes ----
        Section("Quotes") {
            GlassButton("New quote each day at ${fmtTime(s.quoteTimeMin)}", { timePick = "quote" }, Modifier.fillMaxWidth())
            GlassToggle("Include my own and AI-added quotes", s.mixMine, { v -> change({ it.copy(mixMine = v) }) { rescheduleRefresh() } })
        }

        // ---- Widget ----
        Section("Home screen widget") {
            Text("Topic", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Everything", widgetTopics.isEmpty(), { widgetTopics = emptySet(); scope.launch { widgetCount = WidgetPin.edit(ctx) { it.copy(tags = emptySet(), pinnedQuoteId = 0) } } })
                com.echo.app.domain.Moods.libraryTags.sorted().filter { it != "devotion" && it != "loss" }.forEach { t ->
                    GlassChip(t.replaceFirstChar { it.uppercase() }, t in widgetTopics, {
                        val n = if (t in widgetTopics) widgetTopics - t else widgetTopics + t
                        widgetTopics = n; scope.launch { widgetCount = WidgetPin.edit(ctx) { it.copy(tags = n, pinnedQuoteId = 0) } }
                    })
                }
            }
            Text("Look (applies instantly)", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                com.echo.app.widget.QuoteWidgetConfig.fonts.forEach { (id, name) ->
                    GlassChip(name, wCfg.font == id, { wCfg = wCfg.copy(font = id); scope.launch { widgetCount = WidgetPin.edit(ctx) { it.copy(font = id) } } })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.echo.app.widget.QuoteWidgetConfig.sizeLabels.forEachIndexed { i, l ->
                    GlassChip(l, wCfg.sizeStep == i, { wCfg = wCfg.copy(sizeStep = i); scope.launch { widgetCount = WidgetPin.edit(ctx) { it.copy(sizeStep = i) } } })
                }
            }
            GlassToggle("Bold", wCfg.bold, { v -> wCfg = wCfg.copy(bold = v); scope.launch { WidgetPin.edit(ctx) { it.copy(bold = v) } } })
            GlassToggle("Italic", wCfg.italic, { v -> wCfg = wCfg.copy(italic = v); scope.launch { WidgetPin.edit(ctx) { it.copy(italic = v) } } })
            GlassToggle("Centre the text", wCfg.centered, { v -> wCfg = wCfg.copy(centered = v); scope.launch { WidgetPin.edit(ctx) { it.copy(centered = v) } } })
            Text("Background: ${wCfg.bgOpacity}%", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            GlassSlider(wCfg.bgOpacity / 100f, { v -> wCfg = wCfg.copy(bgOpacity = (v * 100).toInt()); scope.launch { WidgetPin.edit(ctx) { it.copy(bgOpacity = (v * 100).toInt()) } } })
            Hint(if (widgetCount == 0) "No Echo widget on your home screen yet. Long-press the home screen, open Widgets and add \"Echo quote\"."
                else "Applies to your Echo widgets. To show one exact quote, open it and tap \"Show in widget\".")
        }

        // ---- Lock screen ----
        Section("Lock screen") {
            GlassToggle("Quote as lock screen wallpaper", s.wallpaperOn, { v ->
                change({ it.copy(wallpaperOn = v) }) {
                    if (v) {
                        val q = c.quotes.today()
                        val r = if (q != null) WallpaperApplier.applyQuote(ctx, q, it) else null
                        message = (r as? WallpaperApplier.Result.Failed)?.message
                        if (r is WallpaperApplier.Result.Failed) c.settings.update { st -> st.copy(wallpaperOn = false) }
                    }
                }
            }, description = "Today's quote on a black lock screen. Your home wallpaper is not changed.")
            if (s.wallpaperOn) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Top", "Middle", "Bottom").forEachIndexed { i, l -> GlassChip(l, s.wallpaperPos == i, { change({ it.copy(wallpaperPos = i) }) { refreshNow(ctx) } }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Small", "Medium", "Large").forEachIndexed { i, l -> GlassChip(l, s.wallpaperSize == i, { change({ it.copy(wallpaperSize = i) }) { refreshNow(ctx) } }) }
                }
                GlassButton("Restore my original lock wallpaper", {
                    scope.launch {
                        val r = WallpaperApplier.restore(ctx)
                        c.settings.update { it.copy(wallpaperOn = false) }
                        message = if (r is WallpaperApplier.Result.Failed) r.message else "Your lock wallpaper is back."
                    }
                }, Modifier.fillMaxWidth())
            }
            GlassToggle("Quote notification on the lock screen", s.lockNotifOn, { v -> change({ it.copy(lockNotifOn = v) }) { if (v) needNotifications(); refreshNow(ctx) } },
                description = "Quiet and silent.")
        }

        // ---- Notifications and reminders ----
        Section("Notifications and reminders") {
            GlassToggle("Quote of the day", s.qotdOn, { v -> change({ it.copy(qotdOn = v) }) { if (v) needNotifications(); refreshNow(ctx) } })
            GlassToggle("Daily mood check-in", s.nudgeOn, { v ->
                change({ it.copy(nudgeOn = v) }) { if (v) needNotifications(); AlarmScheduler.scheduleNudge(ctx, v, it.nudgeTimeMin) }
            })
            if (s.nudgeOn) GlassButton("Check-in at ${fmtTime(s.nudgeTimeMin)}", { timePick = "nudge" }, Modifier.fillMaxWidth())
            Text("Snooze for", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15, 30).forEach { m -> GlassChip("$m min", s.defaultSnooze == m, { change({ it.copy(defaultSnooze = m) }) }) }
            }
            if (!AlarmScheduler.canExact(ctx)) GlassButton("Allow exact alarms (needed for reminders)", { ctx.startActivity(AlarmScheduler.exactAlarmSettingsIntent(ctx)) }, Modifier.fillMaxWidth())
            if (!AlarmScheduler.canFullScreen(ctx)) GlassButton("Allow full screen alarm", { ctx.startActivity(AlarmScheduler.fullScreenSettingsIntent(ctx)) }, Modifier.fillMaxWidth())
            GlassButton("Make reminders reliable", onReliable, Modifier.fillMaxWidth())
        }

        // ---- AI ----
        Section("AI") {
            GlassToggle("Use AI", s.aiOn, { v -> change({ it.copy(aiOn = v) }) }, description = "Only what you type or pick is sent to OpenRouter. Never your reminders or history.")
            GlassTextField(keyText, { keyText = it }, placeholder = if (hasKey) "Key saved. Paste a new one to replace it" else "Paste your OpenRouter key")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("Save key", { scope.launch { c.ai.saveKey(keyText); keyText = ""; hasKey = c.ai.hasKey(); if (hasKey) c.settings.update { it.copy(aiOn = true) }; message = if (hasKey) "Key saved (encrypted). AI is on." else "Key removed." } }, enabled = keyText.isNotBlank())
                GlassButton("Remove key", { scope.launch { c.ai.saveKey(""); hasKey = false; change({ it.copy(aiOn = false) }); message = "Key removed." } }, enabled = hasKey)
            }
            GlassButton("Test connection", { scope.launch { message = "Testing..."; message = c.ai.test() } }, Modifier.fillMaxWidth(), enabled = hasKey)
            GlassButton(if (showAdvanced) "Hide model names" else "Change model", { showAdvanced = !showAdvanced }, Modifier.fillMaxWidth())
            if (showAdvanced) {
                var model by remember(s.aiModel) { mutableStateOf(s.aiModel) }
                var fallback by remember(s.aiFallback) { mutableStateOf(s.aiFallback) }
                Text("Model", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                GlassTextField(model, { model = it; change({ st -> st.copy(aiModel = it.trim()) }) })
                Text("Fallback model", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                GlassTextField(fallback, { fallback = it; change({ st -> st.copy(aiFallback = it.trim()) }) })
                Hint("Free models change often. Edit the names if one stops working.")
            }
        }

        // ---- Data ----
        Section("Your data") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("Export", { exportLauncher.launch("echo-backup.json") }, Modifier.weight(1f))
                GlassButton("Import", { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.weight(1f))
            }
            GlassButton(if (confirmMood) "Tap again to delete mood history" else "Delete mood history", {
                if (confirmMood) scope.launch { c.moods.clear(); confirmMood = false; message = "Mood history deleted." } else confirmMood = true
            }, Modifier.fillMaxWidth())
        }

        Text("Echo 1.0.7. Everything stays on your phone. No account, no tracking.", style = MaterialTheme.typography.bodySmall, color = EchoColors.White40, modifier = Modifier.padding(horizontal = 4.dp))
        Spacer(Modifier.height(16.dp))
    }

    when (timePick) {
        "quote" -> TimeDialog(s.quoteTimeMin, { timePick = null }) { m -> change({ it.copy(quoteTimeMin = m) }) { rescheduleRefresh() }; timePick = null }
        "nudge" -> TimeDialog(s.nudgeTimeMin, { timePick = null }) { m -> change({ it.copy(nudgeTimeMin = m) }) { AlarmScheduler.scheduleNudge(ctx, it.nudgeOn, m) }; timePick = null }
    }
    pendingImport?.let { uri ->
        com.echo.app.ui.components.GlassSheet({ pendingImport = null }) {
            Text("Replace your data?", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text("This replaces your own quotes, reminders, history and mood entries with the backup.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
            Spacer(Modifier.height(16.dp))
            GlassButton("Import", {
                pendingImport = null
                scope.launch { message = runCatching { Backup.import(ctx, uri) }.getOrElse { "That file could not be read as an Echo backup." } }
            }, Modifier.fillMaxWidth(), prominent = true)
            Spacer(Modifier.height(8.dp))
            GlassButton("Cancel", { pendingImport = null }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
        }
    }
}
