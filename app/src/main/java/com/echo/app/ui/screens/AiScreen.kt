package com.echo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.echo.app.ai.AiRepository
import com.echo.app.container
import com.echo.app.data.QuoteEntity
import com.echo.app.share.Sharing
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassTextField
import com.echo.app.ui.Hint
import com.echo.app.ui.theme.EchoColors
import kotlinx.coroutines.launch

private val presets = listOf(
    "Motivation", "Courage", "Hope", "Calm", "Discipline", "Focus", "Patience", "Gratitude",
    "Love", "Wisdom", "Humility", "Stoic", "Success", "Friendship", "Morning energy", "Exam stress",
)

/** Dedicated AI page: pick or type the kind of quote you want, and only that kind comes back. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiScreen(onOpenSettings: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf<Boolean?>(null) }
    var picked by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val results = remember { mutableStateListOf<AiRepository.Suggestion>() }
    val savedIds = remember { androidx.compose.runtime.mutableStateMapOf<String, Long>() }
    val library by c.db.quotes().observeAi().collectAsState(emptyList())
    var shownFor by remember { mutableStateOf("") }
    var elapsed by remember { mutableStateOf(0) }
    var job by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var freshNote by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(busy) { elapsed = 0; while (busy) { kotlinx.coroutines.delay(1000); elapsed++ } }

    LaunchedEffect(Unit) { ready = c.ai.ready() }

    fun ask(request: String, more: Boolean = false) {
        if (request.isBlank() || busy) return
        job = scope.launch {
            busy = true; error = null
            try {
                val avoid = if (more) results.map { it.text } else emptyList()
                val r = c.ai.suggest(request, 5, avoid)
                if (r == null) error = c.ai.lastError ?: "Could not get suggestions right now."
                else { results.clear(); results.addAll(r); shownFor = request }
            } catch (e: kotlinx.coroutines.CancellationException) {
                error = "Stopped."
                throw e
            } catch (e: Exception) {
                error = "Something went wrong. Please try again."
            } finally { busy = false }
        }
    }

    ScreenFrame(title = "AI") {
        when (ready) {
            null -> {}
            false -> GlassCard {
                Text("AI is off", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text("Add your OpenRouter key and turn on Use AI in Settings. It stays on your phone.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
                Spacer(Modifier.height(12.dp))
                GlassButton("Open Settings", onOpenSettings, Modifier.fillMaxWidth(), prominent = true)
                GlassButton("I have turned it on", { scope.launch { ready = c.ai.ready() } }, Modifier.fillMaxWidth())
            }
            true -> {
                Text("Pick what you want, or type your own. You only get that kind.", style = MaterialTheme.typography.bodyLarge, color = EchoColors.White70)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { p ->
                        GlassChip(p, picked == p, { picked = p; typed = ""; ask(p) })
                    }
                }
                GlassCard {
                    Text("Or ask for something specific", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    GlassTextField(typed, { typed = it; if (it.isNotBlank()) picked = null }, placeholder = "e.g. quotes about starting again")
                    Spacer(Modifier.height(8.dp))
                    GlassButton(if (busy) "Thinking..." else "Show me", { ask(typed.trim()) }, Modifier.fillMaxWidth(), prominent = true, enabled = typed.isNotBlank() && !busy)
                }
                if (busy) {
                    Hint("Asking the AI... ${elapsed}s. Free models can take up to a minute.")
                    GlassButton("Stop", { job?.cancel() }, Modifier.fillMaxWidth())
                }
                GlassCard {
                    Text("New quotes every day", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("Echo adds a few new quotes each day on its own while AI is on. You can add some right now too.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
                    Spacer(Modifier.height(8.dp))
                    GlassButton("Add new quotes now", {
                        if (!busy) job = scope.launch {
                            busy = true; freshNote = null
                            try {
                                val n = com.echo.app.ai.FreshQuotes.topUp(ctx, force = true, count = 5)
                                freshNote = when {
                                    n > 0 -> "Added $n new quotes. Find them in Library under My quotes."
                                    n == -1 -> "AI is off."
                                    n == 0 -> "Nothing new came back. Try again."
                                    else -> c.ai.lastError ?: "Could not get quotes right now."
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) { freshNote = "Stopped."; throw e }
                            catch (e: Exception) { freshNote = "Something went wrong. Please try again." }
                            finally { busy = false }
                        }
                    }, Modifier.fillMaxWidth(), enabled = !busy)
                    freshNote?.let { Spacer(Modifier.height(6.dp)); Hint(it) }
                }
                error?.let { Hint(it) }
                if (results.isNotEmpty()) {
                    Text("Only: $shownFor", style = MaterialTheme.typography.titleMedium)
                    results.toList().forEach { s ->
                        val savedId = savedIds[s.text]
                        GlassCard {
                            Text(s.text, style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.height(6.dp))
                            Text(s.author, style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                            Spacer(Modifier.height(10.dp))
                            if (savedId == null) {
                                Text("Save this quote?", style = MaterialTheme.typography.labelLarge)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassButton("Yes", { scope.launch { savedIds[s.text] = saveAi(c, s) } }, Modifier.weight(1f), prominent = true)
                                    GlassButton("No", { results.remove(s) }, Modifier.weight(1f))
                                }
                            } else {
                                Text("Saved to your AI library below.", style = MaterialTheme.typography.labelMedium, color = EchoColors.White70)
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GlassButton("Show in widget", { scope.launch { com.echo.app.widget.WidgetPin.pinWithMessage(ctx, savedId) } }, prominent = true)
                                    GlassButton("Share", { Sharing.shareText(ctx, QuoteEntity(text = s.text, author = s.author, language = "en", kind = "ai")) })
                                }
                            }
                        }
                    }
                    GlassButton(if (busy) "Thinking..." else "Show more like this", { ask(shownFor, more = true) }, Modifier.fillMaxWidth(), enabled = !busy)
                    Hint("AI can get attributions wrong. Quotes you save are marked as AI suggestions.")
                }
                Text("My AI library", style = MaterialTheme.typography.titleMedium)
                if (library.isEmpty()) Hint("Quotes you save from the AI appear here. You can put any of them on your home screen widget.")
                library.forEach { q ->
                    GlassCard {
                        Text(q.text, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(6.dp))
                        Text(q.author, style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassButton("Show in widget", { scope.launch { com.echo.app.widget.WidgetPin.pinWithMessage(ctx, q.id) } }, prominent = true)
                            GlassButton("Share", { Sharing.shareText(ctx, q) })
                            GlassButton("Delete", { scope.launch { c.quotes.delete(q.id) } })
                        }
                    }
                }
            }
        }
    }
}

private suspend fun saveAi(c: com.echo.app.AppContainer, s: AiRepository.Suggestion): Long =
    c.quotes.save(QuoteEntity(text = s.text, author = s.author, language = "en", kind = "ai", aiWritten = s.author == "Written by AI", source = "Suggested by AI", licenseNote = "AI suggestion, not verified"))
