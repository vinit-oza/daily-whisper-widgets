package com.echo.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.echo.app.MainActivity
import com.echo.app.R
import com.echo.app.container
import com.echo.app.data.ReminderEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

data class ReminderRow(val reminder: ReminderEntity, val whenText: String, val streak: Int)

private val ReminderIdKey = ActionParameters.Key<Long>("reminder_id")

class RemindersWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 40.dp), DpSize(180.dp, 110.dp), DpSize(250.dp, 200.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val c = context.container
        // Never let a data problem leave the widget showing "can't load": fall back to an empty list.
        val rows = runCatching {
            c.reminders.all().filter { it.enabled }
                .mapNotNull { r -> com.echo.app.alarm.AlarmScheduler.nextFiring(r)?.let { r to it } }
                .sortedBy { it.second }.take(5)
                .map { (r, at) ->
                    val day = when (at.toLocalDate()) {
                        LocalDate.now() -> "Today"
                        LocalDate.now().plusDays(1) -> "Tomorrow"
                        else -> at.format(DateTimeFormatter.ofPattern("EEE d MMM"))
                    }
                    ReminderRow(r, "$day, ${at.format(DateTimeFormatter.ofPattern("h:mm a"))}", runCatching { c.reminders.streak(r).current }.getOrDefault(0))
                }
        }.getOrDefault(emptyList())
        provideContent { Content(rows) }
    }
}

class RemindersWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RemindersWidget()
}

class MarkDoneAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[ReminderIdKey] ?: return
        val c = context.container
        val done = runCatching { c.reminders.byId(id)?.let { c.reminders.markDone(it) } }.getOrNull() == true
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            android.widget.Toast.makeText(context, if (done) "Marked done" else "Nothing due to mark right now", android.widget.Toast.LENGTH_SHORT).show()
        }
        RemindersWidget().update(context, glanceId)
        RemindersWidget().updateAll(context)
    }
}

@Composable
private fun Content(rows: List<ReminderRow>) {
    val h = LocalSize.current.height
    val max = when { h < 110.dp -> 1; h < 200.dp -> 3; else -> 5 }
    val white = ColorProvider(Color.White)
    val soft = ColorProvider(Color.White.copy(alpha = 0.65f))
    Box(GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_border))) {
        Box(GlanceModifier.fillMaxSize().padding(1.dp).cornerRadius(24.dp).background(ColorProvider(Color.Black.copy(alpha = 0.72f)))) {
            Column(GlanceModifier.fillMaxSize().padding(12.dp)) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Reminders", style = TextStyle(color = soft, fontSize = 12.sp, fontWeight = FontWeight.Medium), modifier = GlanceModifier.defaultWeight())
                    Image(
                        ImageProvider(R.drawable.ic_add), contentDescription = "New reminder", colorFilter = ColorFilter.tint(white),
                        modifier = GlanceModifier.size(32.dp).padding(6.dp).clickable(
                            actionStartActivity(Intent(androidx.glance.LocalContext.current, MainActivity::class.java)
                                .putExtra(MainActivity.EXTRA_ROUTE, "reminder/new")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)),
                        ),
                    )
                }
                if (rows.isEmpty()) {
                    Text("Nothing coming up", style = TextStyle(color = soft, fontSize = 14.sp))
                }
                rows.take(max).forEach { r ->
                    Spacer(GlanceModifier.height(4.dp))
                    Row(
                        GlanceModifier.fillMaxWidth().padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            GlanceModifier.defaultWeight().clickable(actionStartActivity(
                                Intent(androidx.glance.LocalContext.current, MainActivity::class.java)
                                    .setData(android.net.Uri.parse("echo://reminder/${r.reminder.id}"))
                                    .putExtra(MainActivity.EXTRA_ROUTE, "reminder/${r.reminder.id}")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                            )),
                        ) {
                            Text(r.reminder.title, maxLines = 1, style = TextStyle(color = white, fontSize = 15.sp))
                            Text(r.whenText, maxLines = 1, style = TextStyle(color = soft, fontSize = 11.sp))
                        }
                        if (r.streak > 0) Text("${r.streak}d", style = TextStyle(color = soft, fontSize = 12.sp, fontWeight = FontWeight.Medium))
                        Image(
                            ImageProvider(R.drawable.ic_check), contentDescription = "Mark ${r.reminder.title} done", colorFilter = ColorFilter.tint(white),
                            modifier = GlanceModifier.size(40.dp).padding(8.dp)
                                .clickable(actionRunCallback<MarkDoneAction>(actionParametersOf(ReminderIdKey to r.reminder.id))),
                        )
                    }
                }
            }
        }
    }
}
