package com.echo.app.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.echo.app.container
import com.echo.app.data.ReminderEntity
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.EchoTheme
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Full screen alarm page, shown over the lock screen when the phone is locked. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val popup = intent.getBooleanExtra(Notifier.EXTRA_POPUP, false)
        val id = intent.getLongExtra(Notifier.EXTRA_ID, -1)
        val day = intent.getLongExtra(Notifier.EXTRA_DAY, 0)
        val minute = intent.getIntExtra(Notifier.EXTRA_MIN, 0)
        var reminder by mutableStateOf<ReminderEntity?>(null)
        var defaultSnooze by mutableStateOf(10)
        lifecycleScope.launch {
            reminder = container.reminders.byId(id)
            defaultSnooze = container.settings.get().defaultSnooze
        }
        fun act(action: String, snooze: Int = 10) = lifecycleScope.launch {
            ReminderActions.handle(this@AlarmActivity, action, id, day, minute, snooze)
            finish()
        }
        setContent {
            EchoTheme {
                val r = reminder
                val s = r?.snoozeMinutes?.takeIf { it > 0 } ?: defaultSnooze
                var chosen by androidx.compose.runtime.remember(s) { mutableStateOf(s) }
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    if (popup) {
                        Text("It's time", style = MaterialTheme.typography.titleLarge, color = EchoColors.White70)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern("h:mm a")),
                        style = MaterialTheme.typography.displaySmall, color = EchoColors.White70)
                    Spacer(Modifier.height(16.dp))
                    Text(r?.title ?: "Reminder", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    if (!r?.note.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(r!!.note, style = MaterialTheme.typography.bodyLarge, color = EchoColors.White70, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(40.dp))
                    GlassButton("Done", { act(Notifier.ACTION_DONE) }, Modifier.fillMaxWidthCompat(), prominent = true)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { m -> GlassChip("$m min", chosen == m, { chosen = m }) }
                    }
                    Spacer(Modifier.height(8.dp))
                    GlassButton("Snooze $chosen min", { act(Notifier.ACTION_SNOOZE, chosen) }, Modifier.fillMaxWidthCompat())
                    Spacer(Modifier.height(12.dp))
                    GlassButton("Skip this one", { act(Notifier.ACTION_SKIP) }, Modifier.fillMaxWidthCompat())
                }
            }
        }
    }
}

private fun Modifier.fillMaxWidthCompat() = this.fillMaxWidth()
