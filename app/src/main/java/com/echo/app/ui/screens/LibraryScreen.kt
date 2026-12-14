package com.echo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import com.echo.app.AppContainer
import com.echo.app.R
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.data.QuoteEntity
import com.echo.app.data.QuoteFilter
import com.echo.app.share.Sharing
import com.echo.app.ui.Hint
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassSheet
import com.echo.app.ui.components.GlassTextField
import com.echo.app.ui.components.QuoteDetailSheet
import com.echo.app.ui.components.QuoteEditorSheet
import com.echo.app.ui.components.QuoteListCard
import com.echo.app.ui.components.kindLabels
import com.echo.app.ui.factoryOf
import com.echo.app.ui.theme.EchoColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LibraryVM(private val c: AppContainer) : ViewModel() {
    val filter = MutableStateFlow(QuoteFilter())
    val searchText = MutableStateFlow("")
    val authors = MutableStateFlow<List<String>>(emptyList())
    val similar = MutableStateFlow<List<QuoteEntity>>(emptyList())
    val aiMessage = MutableStateFlow<String?>(null)
    val aiDraft = MutableStateFlow<QuoteEntity?>(null)
    val aiBusy = MutableStateFlow(false)
    val settings: StateFlow<AppSettings> = c.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
    val items = filter.debounce(150).flatMapLatest { c.quotes.paged(it) }.cachedIn(viewModelScope)

    init { viewModelScope.launch { authors.value = c.quotes.authors() } }

    fun update(f: (QuoteFilter) -> QuoteFilter) { filter.value = f(filter.value) }
    fun setSearch(s: String) { searchText.value = s; update { it.copy(search = s) } }
    fun isFav(id: Long) = c.quotes.isFavourite(id)
    fun toggleFav(id: Long) { viewModelScope.launch { c.quotes.toggleFavourite(id) } }
    fun save(q: QuoteEntity) { viewModelScope.launch { c.quotes.save(q); authors.value = c.quotes.authors(); com.echo.app.widget.WidgetUpdater.quotes(c.context) } }
    fun delete(id: Long) { viewModelScope.launch { c.quotes.delete(id); authors.value = c.quotes.authors(); com.echo.app.widget.WidgetUpdater.quotes(c.context) } }
    suspend fun byId(id: Long) = c.quotes.byId(id)
    fun similarTo(q: QuoteEntity) { viewModelScope.launch { similar.value = c.quotes.similarTo(q) } }
    fun clearSimilar() { similar.value = emptyList() }
    suspend fun aiReady() = c.ai.ready()

    fun writeSomething(language: String, theme: String) {
        viewModelScope.launch {
            aiBusy.value = true; aiMessage.value = null
            val t = c.ai.write(language, theme)
            if (t == null) aiMessage.value = "Could not write right now. Try again in a moment."
            else aiDraft.value = QuoteEntity(text = t, author = "Written by AI", language = language, kind = "motivation", aiWritten = true, isUserAdded = true, source = "Written by AI")
            aiBusy.value = false
        }
    }
    fun clearDraft() { aiDraft.value = null }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(openQuoteId: Long? = null, onConsumed: () -> Unit = {}) {
    val ctx = LocalContext.current
    val vm: LibraryVM = viewModel(factory = factoryOf { LibraryVM(ctx.container) })
    val filter by vm.filter.collectAsState()
    val search by vm.searchText.collectAsState()
    val authors by vm.authors.collectAsState()
    val settings by vm.settings.collectAsState()
    val similar by vm.similar.collectAsState()
    val draft by vm.aiDraft.collectAsState()
    val aiBusy by vm.aiBusy.collectAsState()
    val aiMessage by vm.aiMessage.collectAsState()
    val paged = vm.items.collectAsLazyPagingItems()
    var open by remember { mutableStateOf<QuoteEntity?>(null) }
    var editing by remember { mutableStateOf<QuoteEntity?>(null) }
    var adding by remember { mutableStateOf(false) }
    var showAuthors by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var aiOn by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { aiOn = vm.aiReady() }
    LaunchedEffect(openQuoteId) { openQuoteId?.let { open = vm.byId(it); onConsumed() } }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp)) {
        Text(stringResource(R.string.tab_library), style = MaterialTheme.typography.displaySmall, modifier = Modifier.height(72.dp).padding(top = 14.dp))
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassTextField(search, vm::setSearch, placeholder = "Search quotes, poets, words")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip("All", filter.kinds.isEmpty() && !filter.onlyMine && !filter.favouritesOnly, {
                            vm.update { it.copy(kinds = emptySet(), onlyMine = false, favouritesOnly = false, author = null) }
                        })
                        kindLabels.forEach { (k, l) ->
                            GlassChip(l, k in filter.kinds, { vm.update { f -> f.copy(kinds = if (k in f.kinds) f.kinds - k else setOf(k), onlyMine = false) } })
                        }
                        GlassChip("Favourites", filter.favouritesOnly, { vm.update { it.copy(favouritesOnly = !it.favouritesOnly) } })
                        GlassChip("My quotes", filter.onlyMine, { vm.update { it.copy(onlyMine = !it.onlyMine, kinds = emptySet()) } })
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassChip(filter.author ?: "Author", filter.author != null, { if (filter.author != null) vm.update { it.copy(author = null) } else showAuthors = true })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassButton("Add my own", { adding = true }, prominent = true)
                        if (aiOn) GlassButton(if (aiBusy) "Writing..." else "Write me something", { showAi = true }, enabled = !aiBusy)
                    }
                    aiMessage?.let { Hint(it) }
                }
            }
            if (paged.itemCount == 0) {
                item { GlassCard { Text("Nothing here yet.", style = MaterialTheme.typography.bodyLarge); Hint("Try another filter, or add your own.") } }
            }
            items(count = paged.itemCount, key = paged.itemKey { it.id }) { i ->
                paged[i]?.let { q -> QuoteListCard(q, settings.showHinglish) { open = q } }
            }
        }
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
            onEdit = if (q.isUserAdded) ({ editing = q; open = null }) else null,
            onDelete = if (q.isUserAdded) ({ vm.delete(q.id); open = null }) else null,
        )
    }
    if (adding) QuoteEditorSheet(null, onDismiss = { adding = false }) { vm.save(it); adding = false }
    editing?.let { q -> QuoteEditorSheet(q, onDismiss = { editing = null }) { vm.save(it); editing = null } }
    draft?.let { d -> QuoteEditorSheet(d, aiDraft = true, onDismiss = { vm.clearDraft() }) { vm.save(it); vm.clearDraft() } }
    if (showAuthors) {
        GlassSheet({ showAuthors = false }) {
            Text("Poets and authors", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    authors.forEach { a -> GlassChip(a, filter.author == a, { vm.update { it.copy(author = a) }; showAuthors = false }) }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    if (showAi) {
        var lang by remember { mutableStateOf("en") }
        var theme by remember { mutableStateOf("") }
        GlassSheet({ showAi = false }) {
            Text("Write me something", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Hint("AI writes a short original line. It is always labelled \"Written by AI\" and never credited to a real poet. Only the theme you type is sent.")
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("English", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            }
            Spacer(Modifier.height(12.dp))
            GlassTextField(theme, { theme = it }, placeholder = "Theme (for example, patience)")
            Spacer(Modifier.height(12.dp))
            GlassButton("Write", { vm.writeSomething(lang, theme); showAi = false }, Modifier.fillMaxWidth(), prominent = true)
            Spacer(Modifier.height(12.dp))
        }
    }
}
