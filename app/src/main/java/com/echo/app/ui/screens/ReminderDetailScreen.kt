package com.echo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echo.app.R
import com.echo.app.container
import com.echo.app.data.ReminderLogEntity
import com.echo.app.domain.StreakResult
import com.echo.app.ui.Hint
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.fmtDate
import com.echo.app.ui.fmtTime
import com.echo.app.ui.theme.EchoColors
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ReminderDetailScreen(id: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val reminder by c.reminders.observe(id).collectAsState(null)
    val logs by c.reminders.observeLogs(id, 90).collectAsState(emptyList())
    val settings by c.settings.flow.collectAsState(com.echo.app.data.AppSettings())
    var streak by remember { mutableStateOf(StreakResult(0, 0)) }
    var days by remember { mutableStateOf<List<Pair<LocalDate, String?>>>(emptyList()) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var milestone by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(reminder, logs) {
        reminder?.let { streak = c.reminders.streak(it); days = c.reminders.dayStates(it) }
    }

    ScreenFrame(
        title = reminder?.title ?: "Reminder", bottomInset = false,
        action = { RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack) },
    ) {
        val r = reminder ?: return@ScreenFrame
        GlassCard {
            Text(repeatSummary(r), style = MaterialTheme.typography.bodyLarge)
            if (r.note.isNotBlank()) Hint(r.note)
            Spacer(Modifier.height(4.dp))
            Hint(when (r.mode) { "ALARM" -> "Full alarm"; "POPUP" -> "Pop-up (not an alarm)"; else -> "Gentle notification" })
        }
        GlassCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Stat("Current", streak.current)
                Stat("Best", streak.best)
            }
            milestone?.let { m -> Spacer(Modifier.height(8.dp)); Text("$m days in a row. Well done.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70) }
        }
        GlassCard {
            Text("Last 4 weeks", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            val padded = List((days.firstOrNull()?.first?.dayOfWeek?.value ?: 1) - 1) { null } + days
            Column(Modifier.semantics { contentDescription = "Four week calendar. ${days.count { it.second == "DONE" }} days done." }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                padded.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        for (i in 0 until 7) {
                            val d = week.getOrNull(i)
                            val color = when (d?.second) {
                                "DONE" -> EchoColors.White
                                "BROKEN" -> EchoColors.White.copy(alpha = 0.22f)
                                "PENDING" -> EchoColors.White.copy(alpha = 0.50f)
                                else -> EchoColors.White.copy(alpha = 0.06f)
                            }
                            Box(Modifier.size(28.dp).clip(CircleShape).background(color))
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Hint("Bright = done. Faint = skipped or missed. Empty = not scheduled.")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassButton("Mark done", {
                scope.launch {
                    if (c.reminders.markDone(r)) {
                        val s = c.reminders.streak(r)
                        milestone = com.echo.app.domain.StreakCalculator.milestoneFor(s.current)
                    }
                }
            }, Modifier.weight(1f), prominent = true)
            GlassButton("Edit", { editing = true }, Modifier.weight(1f))
        }
        GlassButton(if (confirmDelete) "Tap again to delete" else "Delete reminder", {
            if (confirmDelete) scope.launch { c.reminders.delete(id); onBack() } else confirmDelete = true
        }, Modifier.fillMaxWidth())

        Text("History", style = MaterialTheme.typography.titleMedium)
        val shown = logs.filter { it.outcome != "PENDING" || it.scheduledEpochDay >= LocalDate.now().toEpochDay() - 1 }.sortedWith(compareByDescending<ReminderLogEntity> { it.scheduledEpochDay }.thenByDescending { it.scheduledMinute })
        if (shown.isEmpty()) Hint("Nothing yet.")
        shown.take(60).forEach { l ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${fmtDate(l.scheduledEpochDay)}, ${fmtTime(l.scheduledMinute)}", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70, modifier = Modifier.weight(1f))
                Text(l.outcome.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (editing) ReminderEditor(r, settings, { editing = false }) { saved -> scope.launch { c.reminders.save(saved) }; editing = false }
    }
}

@Composable
private fun Stat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$value", style = MaterialTheme.typography.displaySmall)
        Text(label, style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
    }
}
