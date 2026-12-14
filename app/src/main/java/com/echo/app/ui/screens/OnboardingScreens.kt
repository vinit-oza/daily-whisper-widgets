package com.echo.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.echo.app.alarm.Notifier
import com.echo.app.container
import com.echo.app.data.AppSettings
import com.echo.app.lockscreen.WallpaperApplier
import com.echo.app.ui.Hint
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassToggle
import com.echo.app.ui.theme.EchoColors
import com.echo.app.work.RefreshScheduler
import com.echo.app.work.refreshNow
import kotlinx.coroutines.launch

/** Shown once on first launch. Both lock screen layers start off; this just offers them. */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val scope = rememberCoroutineScope()
    var wallpaper by remember { mutableStateOf(false) }
    var notif by remember { mutableStateOf(false) }
    var qotd by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var apiKey by remember { mutableStateOf("") }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    ScreenFrame(title = "Welcome to Echo", bottomInset = false) {
        Text("A quiet place for quotes and reminders that ring. Everything stays on your phone.", style = MaterialTheme.typography.bodyLarge, color = EchoColors.White70)
        GlassCard {
            Text("Put today's quote on your lock screen?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            GlassToggle("Lock screen wallpaper", wallpaper, { wallpaper = it }, description = "Your home wallpaper is never touched. You can restore the old lock wallpaper in Settings.")
            GlassToggle("Lock screen quote notification", notif, { notif = it }, description = "Quiet and silent.")
            GlassToggle("Daily quote notification", qotd, { qotd = it }, description = "At 7:00 AM, with Save, Share and Next.")
            Hint("You can change all of this later in Settings, including the time.")
        }
        GlassCard {
            Text("Optional AI suggestions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("Paste your OpenRouter key once. It is stored encrypted on this phone and never asked for again. Leave blank to skip; you can add or change it in Settings.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
            Spacer(Modifier.height(8.dp))
            com.echo.app.ui.components.GlassTextField(apiKey, { apiKey = it }, placeholder = "OpenRouter key (optional)")
        }
        note?.let { Hint(it) }
        GlassButton("Continue", {
            scope.launch {
                if (apiKey.isNotBlank()) { c.ai.saveKey(apiKey.trim()); c.settings.update { it.copy(aiOn = true) } }
                c.settings.update { it.copy(wallpaperOn = wallpaper, lockNotifOn = notif, qotdOn = qotd, firstRunDone = true) }
                if ((notif || qotd) && Build.VERSION.SDK_INT >= 33 && !Notifier.canPost(ctx)) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                RefreshScheduler.schedule(ctx, c.settings.get())
                val s = c.settings.get()
                if (wallpaper) {
                    c.quotes.today()?.let { q ->
                        val r = WallpaperApplier.applyQuote(ctx, q, s)
                        if (r is WallpaperApplier.Result.Failed) { c.settings.update { it.copy(wallpaperOn = false) }; note = r.message }
                    }
                }
                refreshNow(ctx)
                onDone()
            }
        }, Modifier.fillMaxWidth(), prominent = true)
    }
}

/** One-time guide for phones that kill background apps. Never forced. */
@Composable
fun ReliableScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val brand = Build.MANUFACTURER.lowercase()
    val tip = when {
        "xiaomi" in brand || "redmi" in brand || "poco" in brand -> "Xiaomi, Redmi, Poco: open Security > Permissions > Autostart and turn Echo on. In the app's info, set Battery saver to \"No restrictions\"."
        "oppo" in brand || "realme" in brand || "oneplus" in brand -> "Oppo, Realme, OnePlus: in the app's info, Battery usage, allow background activity and auto launch."
        "vivo" in brand || "iqoo" in brand -> "Vivo: Settings > Battery > Background power consumption, set Echo to allow. Also allow Autostart."
        "samsung" in brand -> "Samsung: Settings > Battery > Background usage limits. Remove Echo from \"Sleeping apps\" and \"Deep sleeping apps\"."
        else -> "In the app's info, set Battery to Unrestricted, and allow background activity and autostart if your phone has those options."
    }
    ScreenFrame(
        title = "Reliable reminders", bottomInset = false,
        action = { RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), onBack) },
    ) {
        GlassCard {
            Text("Why this matters", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text("Many phones stop apps they think you are not using. That can make an alarm come late or not at all. Allowing Echo to run freely fixes it. It is optional, and uses very little battery because Echo has no background service.", style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
        }
        GlassCard {
            Text("Steps for your phone", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(tip, style = MaterialTheme.typography.bodyMedium, color = EchoColors.White70)
            Spacer(Modifier.height(12.dp))
            GlassButton("Battery optimisation settings", {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }, Modifier.fillMaxWidth(), prominent = true)
            Spacer(Modifier.height(8.dp))
            GlassButton("Echo's app settings", {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
            }, Modifier.fillMaxWidth())
        }
        GlassButton("Done", { scope.launch { ctx.container.settings.update { it.copy(reliableShown = true) }; onBack() } }, Modifier.fillMaxWidth())
    }
}
