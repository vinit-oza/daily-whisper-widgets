package com.echo.app.ui.components

import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.echo.app.data.QuoteEntity
import com.echo.app.domain.Moods
import com.echo.app.ui.Hint
import com.echo.app.ui.familyFor
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.poetStyle
import com.echo.app.ui.theme.quoteStyle

val kindLabels = listOf("motivation" to "Motivation")
fun kindLabel(kind: String) = if (kind == "ai") "AI" else kindLabels.firstOrNull { it.first == kind }?.second ?: kind

/** Compact card used in lists. */
@Composable
fun QuoteListCard(q: QuoteEntity, showHinglish: Boolean = false, onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        val body = if (showHinglish && q.transliteration != null) q.transliteration else q.text
        Text(body, style = quoteStyle(familyFor(q)).copy(fontSize = MaterialTheme.typography.bodyLarge.fontSize, lineHeight = MaterialTheme.typography.bodyLarge.lineHeight * 1.1f), maxLines = 5)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (q.aiWritten) "Written by AI" else q.author, style = poetStyle(familyFor(q)), modifier = Modifier.weight(1f))
            Text(kindLabel(q.kind), style = MaterialTheme.typography.labelSmall, color = EchoColors.White40)
        }
    }
}

@Composable
fun HeartButton(filled: Boolean, onClick: () -> Unit) {
    val desc = if (filled) "Remove from favourites" else "Save to favourites"
    androidx.compose.foundation.layout.Box(
        Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (filled) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null, tint = EchoColors.White, modifier = Modifier.size(26.dp))
    }
}

/** Full details for one item: meaning, source, favourite, share, more like this, edit/delete for own items. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuoteDetailSheet(
    quote: QuoteEntity,
    favourite: Boolean,
    showHinglish: Boolean,
    similar: List<QuoteEntity>,
    onDismiss: () -> Unit,
    onFavourite: () -> Unit,
    onShareText: () -> Unit,
    onShareImage: () -> Unit,
    onMoreLikeThis: () -> Unit,
    onOpen: (QuoteEntity) -> Unit,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(quote.text, style = quoteStyle(familyFor(quote)))
            if (showHinglish && quote.transliteration != null) {
                Spacer(Modifier.height(12.dp))
                Text(quote.transliteration, style = MaterialTheme.typography.bodyLarge, color = EchoColors.White70)
            }
            Spacer(Modifier.height(14.dp))
            Text(if (quote.aiWritten) "Written by AI" else quote.author, style = poetStyle(familyFor(quote)))
            if (!quote.meaning.isNullOrBlank()) {
                Spacer(Modifier.height(14.dp))
                Text("Meaning", style = MaterialTheme.typography.labelSmall, color = EchoColors.White40)
                Text(quote.meaning, style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
            }
            val sourceLine = listOfNotNull(quote.source, quote.licenseNote).joinToString(" · ")
            if (sourceLine.isNotBlank()) { Spacer(Modifier.height(10.dp)); Hint("Source: $sourceLine") }
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HeartButton(favourite, onFavourite)
                Spacer(Modifier.weight(1f))
                GlassButton("Share text", onShareText, prominent = false)
                Spacer(Modifier.padding(4.dp))
                GlassButton("Share image", onShareImage)
            }
            Spacer(Modifier.height(8.dp))
            val wctx = androidx.compose.ui.platform.LocalContext.current
            val wscope = androidx.compose.runtime.rememberCoroutineScope()
            GlassButton("Show in widget", { wscope.launch { com.echo.app.widget.WidgetPin.pinWithMessage(wctx, quote.id) } }, Modifier.fillMaxWidth(), prominent = true)
            Spacer(Modifier.height(8.dp))
            GlassButton("More like this", onMoreLikeThis, Modifier.fillMaxWidth())
            if (similar.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                similar.forEach { s -> QuoteListCard(s, showHinglish) { onOpen(s) }; Spacer(Modifier.height(8.dp)) }
            }
            if (onEdit != null && onDelete != null) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("Edit", onEdit, Modifier.weight(1f))
                    GlassButton(if (confirmDelete) "Tap again to delete" else "Delete", { if (confirmDelete) onDelete() else confirmDelete = true }, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** Add or edit one of my own items. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuoteEditorSheet(initial: QuoteEntity?, aiDraft: Boolean = false, onDismiss: () -> Unit, onSave: (QuoteEntity) -> Unit) {
    var text by remember { mutableStateOf(initial?.text ?: "") }
    var translit by remember { mutableStateOf(initial?.transliteration ?: "") }
    var meaning by remember { mutableStateOf(initial?.meaning ?: "") }
    var author by remember { mutableStateOf(initial?.author ?: if (aiDraft) "Written by AI" else "Me") }
    var language by remember { mutableStateOf(initial?.language ?: "en") }
    var kind by remember { mutableStateOf(initial?.kind ?: "motivation") }
    var tags by remember { mutableStateOf((initial?.tags ?: ",").split(",").filter { it.isNotBlank() }.toSet()) }
    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (initial == null || initial.id == 0L) "Add my own" else "Edit", style = MaterialTheme.typography.titleLarge)
            GlassTextField(text, { text = it }, placeholder = "The quote", singleLine = false, minLines = 3)
            GlassTextField(meaning, { meaning = it }, placeholder = "Meaning (optional)", singleLine = false, minLines = 2)
            GlassTextField(author, { author = it }, placeholder = "Author (or Me)")
            if (language == "hi") GlassTextField(translit, { translit = it }, placeholder = "Roman spelling (optional)")
            Text("Language", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            }
            Text("Type", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kindLabels.forEach { (k, l) -> GlassChip(l, kind == k, { kind = k }) }
            }
            Text("Moods it suits", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Moods.libraryTags.sorted().forEach { t -> GlassChip(t, t in tags, { tags = if (t in tags) tags - t else tags + t }) }
            }
            GlassButton(
                "Save", enabled = text.isNotBlank(), prominent = true, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onSave(
                        (initial ?: QuoteEntity(text = "", author = "", language = "en", kind = "motivation")).copy(
                            text = text.trim(), meaning = meaning.trim().ifBlank { null },
                            transliteration = translit.trim().ifBlank { null }, author = author.trim().ifBlank { "Me" },
                            language = language, kind = kind,
                            tags = if (tags.isEmpty()) "," else tags.joinToString(",", ",", ","),
                            source = initial?.source ?: "My own", isUserAdded = true,
                            aiWritten = initial?.aiWritten ?: aiDraft,
                        ),
                    )
                },
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
