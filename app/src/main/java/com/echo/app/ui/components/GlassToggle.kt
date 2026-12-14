package com.echo.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.echoSpring

/** A labelled row with a glass switch. The whole row is the 48dp+ touch target. */
@Composable
fun GlassToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).padding(end = 16.dp)) {
            androidx.compose.foundation.layout.Column {
                Text(label, style = MaterialTheme.typography.bodyLarge, color = EchoColors.White)
                if (description != null) {
                    Text(description, style = MaterialTheme.typography.labelMedium, color = EchoColors.White40)
                }
            }
        }
        Switch(checked)
    }
}

@Composable
private fun Switch(checked: Boolean) {
    val track by animateColorAsState(
        if (checked) EchoColors.White.copy(alpha = 0.9f) else EchoColors.White.copy(alpha = 0.10f),
        echoSpring(), label = "track",
    )
    val thumb by animateColorAsState(if (checked) EchoColors.Black else EchoColors.White70, echoSpring(), label = "thumb")
    val x by animateDpAsState(if (checked) 22.dp else 0.dp, echoSpring(), label = "x")
    Box(
        Modifier
            .width(52.dp).height(32.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, EchoColors.White.copy(alpha = 0.16f), CircleShape)
            .padding(4.dp),
    ) {
        Box(Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) }.size(22.dp).clip(CircleShape).background(thumb))
    }
}
