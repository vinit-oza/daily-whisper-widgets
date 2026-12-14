package com.echo.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

object Glass {
    val CardShape: Shape = RoundedCornerShape(26.dp)
    val SheetShape: Shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val PillShape: Shape = RoundedCornerShape(50)
    const val FillAlpha = 0.07f
    const val BorderTopAlpha = 0.20f
    const val BorderBottomAlpha = 0.08f
}

/**
 * Dark translucent panel: white at 6 to 10% fill, 1dp border at about 12 to 18%
 * (brighter at the top edge) and a very soft highlight gradient at the top.
 */
fun Modifier.glass(
    shape: Shape = Glass.CardShape,
    fill: Float = Glass.FillAlpha,
): Modifier = this
    .clip(shape)
    .background(Color.White.copy(alpha = fill))
    .background(
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.07f),
            0.45f to Color.Transparent,
        ),
    )
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = Glass.BorderTopAlpha), Color.White.copy(alpha = Glass.BorderBottomAlpha)),
        ),
        shape = shape,
    )
