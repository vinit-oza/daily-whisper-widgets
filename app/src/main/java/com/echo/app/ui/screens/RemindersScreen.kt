package com.echo.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import com.echo.app.AppContainer
import com.echo.app.R
import com.echo.app.alarm.AlarmScheduler
import com.echo.app.alarm.Notifier
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.data.ReminderEntity
import com.echo.app.domain.RepeatRule
import com.echo.app.domain.RepeatType
import com.echo.app.domain.StreakCalculator
import com.echo.app.domain.StreakResult
import com.echo.app.domain.isStreakable
import com.echo.app.ui.DateDialog
import com.echo.app.ui.Hint
import com.echo.app.ui.TimeDialog
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassSheet
import com.echo.app.ui.components.GlassTextField
import com.echo.app.ui.components.GlassToggle
import com.echo.app.ui.factoryOf
import com.echo.app.ui.fmtDate
import com.echo.app.ui.fmtTime
import com.echo.app.ui.theme.EchoColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

data class ReminderCard(val reminder: ReminderEntity, val streak: StreakResult, val next: LocalDateTime?)

class RemindersVM(private val c: AppContainer) : ViewModel() {
    val cards: StateFlow<List<ReminderCard>> = combine(c.reminders.observeAll(), c.reminders.observeRecent(1)) { list, _ ->
        list.map { ReminderCard(it, c.reminders.streak(it), AlarmScheduler.nextFiring(it)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val settings: StateFlow<AppSettings> = c.settings.flow.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val milestone = MutableStateFlow<Pair<String, Int>?>(null)

    fun save(r: ReminderEntity) { viewModelScope.launch { c.reminders.save(r) } }
    fun toggle(r: ReminderEntity, on: Boolean) { viewModelScope.launch { c.reminders.setEnabled(r, on) } }
    fun markDone(card: ReminderCard) {
        viewModelScope.launch {
            if (c.reminders.markDone(card.reminder)) {
                val s = c.reminders.streak(card.reminder)
                StreakCalculator.milestoneFor(s.current)?.let { milestone.value = card.reminder.title to it }
            }
        }
    }
    fun dismissMilestone() { milestone.value = null }
    fun dismissReliable() { viewModelScope.launch { c.settings.update { it.copy(reliableShown = true) } } }
}

fun repeatSummary(r: ReminderEntity): String {
    val type = runCatching { RepeatType.valueOf(r.repeatType) }.getOrDefault(RepeatType.DAILY)
    val days = (0..6).filter { r.daysMask and (1 shl it) != 0 }.joinToString(", ") { DayOfWeek.of(it + 1).getDisplayName(TextStyle.SHORT, java.util.Locale.getDefault()) }
    return when (type) {
        RepeatType.ONCE -> "Once, ${fmtDate(r.startEpochDay)}"
        RepeatType.DAILY -> "Every day at ${fmtTime(r.hour * 60 + r.minute)}"
        RepeatType.WEEKDAYS -> "Weekdays at ${fmtTime(r.hour * 60 + r.minute)}"
        RepeatType.DAYS -> "$days at ${fmtTime(r.hour * 60 + r.minute)}"
        RepeatType.EVERY_N_HOURS -> "Every ${r.intervalHours} h, ${fmtTime(r.windowStartMin)} to ${fmtTime(r.windowEndMin)}"
        RepeatType.MONTHLY -> "Monthly on day ${r.dayOfMonth} at ${fmtTime(r.hour * 60 + r.minute)}"
    }
}

@Composable
fun RemindersScreen(onOpen: (Long) -> Unit, onReliable: () -> Unit, startNew: Boolean = false, onNewConsumed: () -> Unit = {}) {
    val ctx = LocalContext.current
    val vm: RemindersVM = viewModel(factory = factoryOf { RemindersVM(ctx.container) })
    val cards by vm.cards.collectAsState()
    val settings by vm.settings.collectAsState()
    val milestone by vm.milestone.collectAsState()
    var editing by remember { mutableStateOf<ReminderEntity?>(null) }
    var canExact by remember { mutableStateOf(AlarmScheduler.canExact(ctx)) }
    var canFull by remember { mutableStateOf(AlarmScheduler.canFullScreen(ctx)) }
    var notifOk by remember { mutableStateOf(Notifier.canPost(ctx)) }

    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = Notifier.canPost(ctx) }
    // Permissions are re-checked every time the screen is shown again (after coming back from Settings).
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                canExact = AlarmScheduler.canExact(ctx); canFull = AlarmScheduler.canFullScreen(ctx); notifOk = Notifier.canPost(ctx)
            }
        }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(startNew) { if (startNew) { editing = newReminder(settings); onNewConsumed() } }

    ScreenFrame(title = stringResource(R.string.tab_reminders)) {
        if (!notifOk) PermissionCard(
            "Notifications are off",
            "Echo needs permission to show reminders. Without it nothing can ring.",
            if (Build.VERSION.SDK_INT >= 33) "Allow notifications" else "Open settings",
        ) {
            if (Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
            else ctx.startActivity(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName))
        }
        if (!canExact) PermissionCard(
            "Exact alarms are off",
            "To ring at the exact minute (also in battery saver), Echo needs the \"Alarms & reminders\" permission. Until then reminders may be a few minutes late.",
            "Open alarm settings",
        ) { ctx.startActivity(AlarmScheduler.exactAlarmSettingsIntent(ctx)) }
        if (!canFull && cards.any { it.reminder.mode == "ALARM" || it.reminder.mode == "POPUP" }) PermissionCard(
            "Full screen pop-up is off",
            "Without it, alarms and pop-up reminders still show a notification, but the big page will not open over the lock screen.",
            "Open settings",
        ) { ctx.startActivity(AlarmScheduler.fullScreenSettingsIntent(ctx)) }
        if (!settings.reliableShown) GlassCard(onClick = onReliable) {
            Text("Make reminders reliable", style = MaterialTheme.typography.titleMedium)
            Hint("Some phones stop apps in the background. Tap to see how to prevent that.")
        }

        GlassButton("New reminder", { editing = newReminder(settings) }, Modifier.fillMaxWidth(), prominent = true)
        if (cards.isEmpty()) GlassCard { Text("No reminders yet.", style = MaterialTheme.typography.bodyLarge); Hint("Add one, for example \"Take meds\" every day at 9:00 AM.") }
        cards.forEach { card ->
            val r = card.reminder
            GlassCard(onClick = { onOpen(r.id) }) {
                Text(r.title, style = MaterialTheme.typography.titleMedium)
                Hint(repeatSummary(r))
                GlassToggle("On", r.enabled, { vm.toggle(r, it) })
                Spacer(Modifier.height(8.dp))
                val nextText = card.next?.let { n ->
                    val d = when (n.toLocalDate()) { LocalDate.now() -> "Today"; LocalDate.now().plusDays(1) -> "Tomorrow"; else -> n.format(DateTimeFormatter.ofPattern("EEE d MMM")) }
                    "Next: $d ${fmtTime(n.hour * 60 + n.minute)}"
                } ?: if (r.enabled) "Finished" else "Off"
                Text(nextText, style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
                if (!canExact && r.enabled) Hint("Approximate time: exact alarms are not allowed.")
                if (RepeatRule.from(r).isStreakable()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Streak ${card.streak.current} · Best ${card.streak.best}", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.height(10.dp))
                GlassButton("Mark done", { vm.markDone(card) }, Modifier.fillMaxWidth())
            }
        }
    }

    editing?.let { e ->
        ReminderEditor(e, settings, onDismiss = { editing = null }) { saved ->
            vm.save(saved); editing = null
            if (!Notifier.canPost(ctx) && Build.VERSION.SDK_INT >= 33) askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    milestone?.let { (title, days) ->
        GlassSheet(vm::dismissMilestone) {
            Text("$days days", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(8.dp))
            Text("You kept \"$title\" going for $days days in a row.", style = MaterialTheme.typography.bodyLarge, color = EchoColors.White70)
            Spacer(Modifier.height(16.dp))
            GlassButton("Nice", vm::dismissMilestone, Modifier.fillMaxWidth(), prominent = true)
            Spacer(Modifier.height(12.dp))
        }
    }
}


@Composable
private fun PermissionCard(title: String, body: String, button: String, onClick: () -> Unit) {
    GlassCard {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
        Spacer(Modifier.height(12.dp))
        GlassButton(button, onClick, prominent = true)
    }
}

fun newReminder(s: AppSettings): ReminderEntity {
    val now = LocalDateTime.now().plusMinutes(5)
    return ReminderEntity(
        title = "", hour = now.hour, minute = now.minute, startEpochDay = LocalDate.now().toEpochDay(),
        repeatType = RepeatType.DAILY.name, daysMask = 0b0011111, vibrate = s.vibrateDefault,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderEditor(initial: ReminderEntity, settings: AppSettings, onDismiss: () -> Unit, onSave: (ReminderEntity) -> Unit) {
    val ctx = LocalContext.current
    var r by remember { mutableStateOf(initial) }
    var pickTime by remember { mutableStateOf<String?>(null) } // "main" | "from" | "to"
    var pickDate by remember { mutableStateOf(false) }
    val type = runCatching { RepeatType.valueOf(r.repeatType) }.getOrDefault(RepeatType.DAILY)

    val ringtone = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            else @Suppress("DEPRECATION") res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            r = r.copy(soundUri = uri?.toString() ?: "silent")
        }
    }

    GlassSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(if (initial.id == 0L) "New reminder" else "Edit reminder", style = MaterialTheme.typography.titleLarge)
            GlassTextField(r.title, { r = r.copy(title = it) }, placeholder = "Title (for example, Take meds)")
            GlassTextField(r.note, { r = r.copy(note = it) }, placeholder = "Note (optional)", singleLine = false, minLines = 2)

            Text("Repeat", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RepeatType.entries.forEach { t -> GlassChip(t.label, type == t, { r = r.copy(repeatType = t.name) }) }
            }

            if (type == RepeatType.DAYS) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DayOfWeek.entries.forEachIndexed { i, d ->
                        GlassChip(d.getDisplayName(TextStyle.SHORT, androidx.compose.ui.platform.LocalConfiguration.current.locales[0]), r.daysMask and (1 shl i) != 0, { r = r.copy(daysMask = r.daysMask xor (1 shl i)) })
                    }
                }
            }
            if (type == RepeatType.EVERY_N_HOURS) {
                Text("Every", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 4, 6, 8, 12).forEach { h -> GlassChip("$h h", r.intervalHours == h, { r = r.copy(intervalHours = h) }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassButton("From ${fmtTime(r.windowStartMin)}", { pickTime = "from" })
                    GlassButton("To ${fmtTime(r.windowEndMin)}", { pickTime = "to" })
                }
            } else {
                GlassButton("Time: ${fmtTime(r.hour * 60 + r.minute)}", { pickTime = "main" }, Modifier.fillMaxWidth())
            }
            if (type == RepeatType.ONCE) GlassButton("Date: ${fmtDate(r.startEpochDay)}", { pickDate = true }, Modifier.fillMaxWidth())
            if (type == RepeatType.MONTHLY) {
                Text("Day of month", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    GlassButton("-", { r = r.copy(dayOfMonth = (r.dayOfMonth - 1).coerceAtLeast(1)) })
                    Text("${r.dayOfMonth}", style = MaterialTheme.typography.titleLarge)
                    GlassButton("+", { r = r.copy(dayOfMonth = (r.dayOfMonth + 1).coerceAtMost(31)) })
                }
                Hint("On shorter months it rings on the last day.")
            }

            Text("When it rings", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Full alarm", r.mode == "ALARM", { r = r.copy(mode = "ALARM") })
                GlassChip("Pop-up (not an alarm)", r.mode == "POPUP", { r = r.copy(mode = "POPUP") })
                GlassChip("Gentle notification", r.mode == "GENTLE", { r = r.copy(mode = "GENTLE") })
            }
            Text("Sound", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Default", r.soundUri.isEmpty(), { r = r.copy(soundUri = "") })
                GlassChip("Silent", r.soundUri == "silent", { r = r.copy(soundUri = "silent") })
                GlassChip(if (r.soundUri.isNotEmpty() && r.soundUri != "silent") "Chosen sound" else "Choose a sound", r.soundUri.isNotEmpty() && r.soundUri != "silent", {
                    val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, if (r.mode == "ALARM") RingtoneManager.TYPE_ALARM else RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                    runCatching { ringtone.launch(i) }
                })
            }
            Hint("To use your own audio file, add it to your phone's sound list (Settings, Sound), then choose it here.")
            GlassToggle("Vibration", r.vibrate, { r = r.copy(vibrate = it) })
            Text("Snooze", style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Default (${settings.defaultSnooze} min)", r.snoozeMinutes == 0, { r = r.copy(snoozeMinutes = 0) })
                listOf(5, 10, 15, 30).forEach { m -> GlassChip("$m min", r.snoozeMinutes == m, { r = r.copy(snoozeMinutes = m) }) }
            }
            val valid = r.title.isNotBlank() && (type != RepeatType.DAYS || r.daysMask != 0) && (type != RepeatType.EVERY_N_HOURS || r.windowEndMin >= r.windowStartMin)
            GlassButton("Save", { onSave(r.copy(title = r.title.trim())) }, Modifier.fillMaxWidth(), enabled = valid, prominent = true)
            Spacer(Modifier.height(12.dp))
        }
    }
    when (pickTime) {
        "main" -> TimeDialog(r.hour * 60 + r.minute, { pickTime = null }) { m -> r = r.copy(hour = m / 60, minute = m % 60); pickTime = null }
        "from" -> TimeDialog(r.windowStartMin, { pickTime = null }) { m -> r = r.copy(windowStartMin = m, hour = m / 60, minute = m % 60); pickTime = null }
        "to" -> TimeDialog(r.windowEndMin, { pickTime = null }) { m -> r = r.copy(windowEndMin = m); pickTime = null }
    }
    if (pickDate) DateDialog(r.startEpochDay, { pickDate = false }) { d -> r = r.copy(startEpochDay = d) }
}
