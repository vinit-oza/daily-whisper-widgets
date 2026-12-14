package com.echo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.Glass
import com.echo.app.ui.theme.glass
import androidx.compose.material3.MaterialTheme

/** [prominent] = solid white pill with black text. Otherwise a glass pill. */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = false,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val shaped = if (prominent) {
        Modifier.clip(Glass.PillShape).background(EchoColors.White)
    } else {
        Modifier.glass(Glass.PillShape, fill = 0.09f)
    }
    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .pressScale(source)
            .alpha(if (enabled) 1f else 0.4f)
            .then(shaped)
            .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 28.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (prominent) EchoColors.Black else EchoColors.White,
        )
    }
}
