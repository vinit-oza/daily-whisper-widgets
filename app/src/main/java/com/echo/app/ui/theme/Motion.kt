package com.echo.app.ui.theme

import android.provider.Settings
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** False when the user turned off animations in system settings ("Remove animations"). */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

/** Short spring used for presses, toggles and sheets (about 250 ms). */
@Composable
fun <T> echoSpring(): FiniteAnimationSpec<T> =
    if (rememberAnimationsEnabled()) spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow) else snap()

/** Crossfade and screen change timing (200 to 350 ms). */
@Composable
fun <T> echoTween(durationMs: Int = 250): FiniteAnimationSpec<T> =
    if (rememberAnimationsEnabled()) tween(durationMs) else snap()
