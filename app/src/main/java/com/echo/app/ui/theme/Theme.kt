package com.echo.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val EchoColorScheme = darkColorScheme(
    primary = EchoColors.White,
    onPrimary = EchoColors.Black,
    secondary = EchoColors.White70,
    onSecondary = EchoColors.Black,
    background = EchoColors.Black,
    onBackground = EchoColors.White,
    surface = EchoColors.Black,
    onSurface = EchoColors.White,
    surfaceVariant = EchoColors.White06,
    onSurfaceVariant = EchoColors.White70,
    outline = EchoColors.White40,
    outlineVariant = EchoColors.White12,
    scrim = EchoColors.Black,
)

/** Dark only for now. */
@Composable
fun EchoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = EchoColorScheme, typography = EchoTypography, content = content)
}
