package com.echo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.DatePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.echo.app.data.QuoteEntity
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.theme.DevanagariFamily
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.Glass
import com.echo.app.ui.theme.LatinFamily
import com.echo.app.ui.theme.glass
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

inline fun <reified T : ViewModel> factoryOf(crossinline make: () -> T) = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <V : ViewModel> create(modelClass: Class<V>): V = make() as V
}

fun familyFor(q: QuoteEntity) = if (q.language == "hi") DevanagariFamily else LatinFamily

fun fmtTime(minuteOfDay: Int): String =
    LocalTime.of((minuteOfDay / 60) % 24, minuteOfDay % 60).format(DateTimeFormatter.ofPattern("h:mm a"))

fun fmtDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy"))

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = EchoColors.White, modifier = modifier.padding(top = 4.dp))

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.labelMedium, color = EchoColors.White40, modifier = modifier)

@Composable
fun GlassSlider(value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float> = 0f..1f, steps: Int = 0, modifier: Modifier = Modifier) {
    Slider(
        value = value, onValueChange = onChange, valueRange = range, steps = steps, modifier = modifier.fillMaxWidth(),
        colors = SliderDefaults.colors(
            thumbColor = EchoColors.White, activeTrackColor = EchoColors.White,
            inactiveTrackColor = EchoColors.White.copy(alpha = 0.15f),
            activeTickColor = EchoColors.Black, inactiveTickColor = EchoColors.White40,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = initialMinute / 60, initialMinute = initialMinute % 60, is24Hour = false)
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.background(EchoColors.Black, Glass.CardShape).glass(fill = 0.10f).padding(20.dp)) {
            TimePicker(state)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { GlassButton("Cancel", onDismiss, Modifier.fillMaxWidth()) }
                Box(Modifier.weight(1f)) { GlassButton("OK", { onPick(state.hour * 60 + state.minute) }, Modifier.fillMaxWidth(), prominent = true) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateDialog(initialEpochDay: Long, onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialEpochDay * 86_400_000L)
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.background(EchoColors.Black, Glass.CardShape).glass(fill = 0.10f).padding(12.dp)) {
            DatePicker(state)
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { GlassButton("Cancel", onDismiss, Modifier.fillMaxWidth()) }
                Box(Modifier.weight(1f)) {
                    GlassButton("OK", { state.selectedDateMillis?.let { onPick(Math.floorDiv(it, 86_400_000L)) }; onDismiss() }, Modifier.fillMaxWidth(), prominent = true)
                }
            }
        }
    }
}
