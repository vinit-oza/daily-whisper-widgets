package com.echo.app.ui.screens

import android.app.Application
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.echo.app.AppContainer
import com.echo.app.R
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.data.MoodEntryEntity
import com.echo.app.data.QuoteEntity
import com.echo.app.domain.Moods
import com.echo.app.share.Sharing
import com.echo.app.ui.Hint
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassTextField
import com.echo.app.ui.components.HeartButton
import com.echo.app.ui.components.QuoteDetailSheet
import com.echo.app.ui.components.QuoteListCard
import com.echo.app.ui.components.kindLabel
import com.echo.app.ui.factoryOf
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.echoTween
import com.echo.app.ui.theme.poetStyle
import com.echo.app.ui.theme.quoteStyle
import com.echo.app.ui.familyFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate

class TodayVM(private val c: AppContainer) : ViewModel() {
    val quote = MutableStateFlow<QuoteEntity?>(null)
    val results = MutableStateFlow<List<QuoteEntity>>(emptyList())
    val resultsNote = MutableStateFlow<String?>(null)
    val busy = MutableStateFlow(false)
    val similar = MutableStateFlow<List<QuoteEntity>>(emptyList())
    val settings: StateFlow<AppSettings> = c.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val moods: StateFlow<List<MoodEntryEntity>> = c.moods.last30().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val favourite: StateFlow<Boolean> = quote.flatMapLatest { q -> if (q == null) kotlinx.coroutines.flow.flowOf(false) else c.quotes.isFavourite(q.id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    init { load() }

    fun load() { viewModelScope.launch { quote.value = c.quotes.today() } }
    fun next() { viewModelScope.launch { quote.value = c.quotes.today(next = true); com.echo.app.widget.WidgetUpdater.quotes(c.context) } }
    fun toggleFav(id: Long) { viewModelScope.launch { c.quotes.toggleFavourite(id) } }
    fun toggleFavQuote() { quote.value?.let { toggleFav(it.id) } }
    fun isFav(id: Long) = c.quotes.isFavourite(id)

    /** Offline keyword rules always run; AI only adds tags when it is on and reachable. */
    fun checkIn(moodKey: String?, text: String) {
        viewModelScope.launch {
            busy.value = true
            val keys = buildSet { moodKey?.let { add(it) }; addAll(Moods.fromText(text)) }
            var extra = emptyList<String>()
            var usedAi = false
            if (text.isNotBlank() && c.ai.ready()) {
                c.ai.tagsForMood(text)?.let { extra = it; usedAi = true }
            }
            val tags = Moods.tagsFor(keys, extra)
            if (keys.isNotEmpty() || text.isNotBlank()) c.moods.add(moodKey ?: keys.firstOrNull() ?: "other", text)
            results.value = if (tags.isEmpty()) c.quotes.forTags(emptySet(), 4) else c.quotes.forTags(tags, 5)
            resultsNote.value = if (tags.isEmpty()) "I could not match those words, so here are a few picks." else if (usedAi) "Matched with AI help" else null
            busy.value = false
        }
    }

    fun similarTo(q: QuoteEntity) {
        viewModelScope.launch {
            val tags = q.tags.split(",").filter { it.isNotBlank() }.toSet()
            similar.value = c.quotes.forTags(tags, 4, q.id)
        }
    }
    fun clearSimilar() { similar.value = emptyList() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(onOpenSettings: () -> Unit, onRoute: String? = null) {
    val ctx = LocalContext.current
    val container = ctx.container
    val vm: TodayVM = viewModel(factory = factoryOf { TodayVM(container) })
    val quote by vm.quote.collectAsState()
    val fav by vm.favourite.collectAsState()
    val settings by vm.settings.collectAsState()
    val results by vm.results.collectAsState()
    val note by vm.resultsNote.collectAsState()
    val busy by vm.busy.collectAsState()
    val moods by vm.moods.collectAsState()
    val similar by vm.similar.collectAsState()
    var mood by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<QuoteEntity?>(null) }

    ScreenFrame(
        title = stringResource(R.string.tab_today),
        action = { RoundIconButton(Icons.Filled.Settings, stringResource(R.string.settings), onOpenSettings) },
    ) {
        val fadeInSpec = echoTween<Float>(300)
        val fadeOutSpec = echoTween<Float>(200)
        GlassCard {
            AnimatedContent(
                targetState = quote, label = "quote",
                transitionSpec = { fadeIn(fadeInSpec) togetherWith fadeOut(fadeOutSpec) },
            ) { q ->
                if (q == null) {
                    Text("Your library is empty. Add your own in the Library tab.", style = MaterialTheme.typography.bodyLarge)
                } else {
                    androidx.compose.foundation.layout.Column {
                        Text(q.text, style = quoteStyle(familyFor(q)))
                        if (settings.showHinglish && q.transliteration != null) {
                            Spacer(Modifier.height(10.dp))
                            Text(q.transliteration, style = MaterialTheme.typography.bodyLarge, color = EchoColors.White70)
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(if (q.aiWritten) "Written by AI" else q.author, style = poetStyle(familyFor(q)))
                        if (!q.meaning.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(q.meaning, style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
                        }
                    }
                }
            }
        }
        quote?.let { q ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton("Next", vm::next, prominent = true)
                HeartButton(fav, vm::toggleFavQuote)
                Spacer(Modifier.weight(1f))
                GlassButton("Details", { open = q })
            }
        }
        GlassCard {
            Text("How are you feeling?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Moods.all.forEach { m -> GlassChip(m.label, mood == m.key, { mood = if (mood == m.key) null else m.key }) }
            }
            Spacer(Modifier.height(12.dp))
            GlassTextField(text, { text = it }, placeholder = "Anything to add? (optional)")
            Spacer(Modifier.height(12.dp))
            GlassButton(
                if (busy) "Finding..." else "Find something for me", { vm.checkIn(mood, text) },
                Modifier.fillMaxWidth(), enabled = !busy && (mood != null || text.isNotBlank()), prominent = true,
            )
            Spacer(Modifier.height(8.dp))
            Hint("Your mood is saved only on this phone.")
        }
        if (results.isNotEmpty()) {
            note?.let { Hint(it) }
            results.forEach { r -> QuoteListCard(r, settings.showHinglish) { open = r } }
        }
        MoodStrip(moods)
    }

    open?.let { q ->
        val f by vm.isFav(q.id).collectAsState(false)
        QuoteDetailSheet(
            quote = q, favourite = f, showHinglish = settings.showHinglish, similar = similar,
            onDismiss = { open = null; vm.clearSimilar() },
            onFavourite = { vm.toggleFav(q.id) },
            onShareText = { Sharing.shareText(ctx, q) },
            onShareImage = { Sharing.shareImage(ctx, q) },
            onMoreLikeThis = { vm.similarTo(q) },
            onOpen = { open = it; vm.clearSimilar() },
            onEdit = null, onDelete = null,
        )
    }
}

/** 30 small dots, oldest to newest. A filled dot means a check-in that day. */
@Composable
private fun MoodStrip(entries: List<MoodEntryEntity>) {
    val today = LocalDate.now().toEpochDay()
    val byDay = entries.groupBy { it.epochDay }
    val logged = byDay.size
    GlassCard {
        Text("Last 30 days", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().semantics { contentDescription = "Mood check-ins in the last 30 days: $logged days" },
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            for (i in 29 downTo 0) {
                val on = byDay.containsKey(today - i)
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (on) EchoColors.White else EchoColors.White12))
            }
        }
        Spacer(Modifier.height(10.dp))
        Hint(if (logged == 0) "No check-ins yet." else "$logged check-in day${if (logged == 1) "" else "s"}. Last: ${byDay.entries.maxByOrNull { it.key }?.value?.last()?.mood?.replace('_', ' ')}")
    }
}
