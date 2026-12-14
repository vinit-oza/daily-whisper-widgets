package com.echo.app.ui.theme

import androidx.compose.ui.graphics.Color

/** True black with white at fixed opacities as the only accent. */
object EchoColors {
    val Black = Color(0xFF000000)
    val White = Color(0xFFFFFFFF)
    val White100 = White
    val White70 = White.copy(alpha = 0.70f)
    val White40 = White.copy(alpha = 0.40f)
    val White12 = White.copy(alpha = 0.12f)
    val White06 = White.copy(alpha = 0.06f)
}
