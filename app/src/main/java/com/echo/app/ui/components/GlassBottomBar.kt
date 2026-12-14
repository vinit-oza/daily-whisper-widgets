package com.echo.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.Glass
import com.echo.app.ui.theme.echoSpring
import com.echo.app.ui.theme.glass

data class BarItem(val label: String, val icon: ImageVector)

/**
 * Floating pill. Fill is mostly opaque on purpose: real backdrop blur on a bar that sits
 * over scrolling content costs GPU every frame, so the bar uses a dark glass panel instead.
 */
@Composable
fun GlassBottomBar(
    items: List<BarItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EchoColors.Black.copy(alpha = 0.78f), Glass.PillShape)
            .glass(Glass.PillShape, fill = 0.08f)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { i, item ->
            val selected = i == selectedIndex
            val source = remember { MutableInteractionSource() }
            val bg by animateColorAsState(
                if (selected) EchoColors.White12 else Color0, echoSpring(), label = "tabBg",
            )
            val tint by animateColorAsState(
                if (selected) EchoColors.White else EchoColors.White.copy(alpha = 0.5f), echoSpring(), label = "tabTint",
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .height(60.dp)
                    .semantics { this.selected = selected }
                    .pressScale(source, 0.95f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(bg)
                    .clickable(interactionSource = source, indication = null, role = Role.Tab) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(item.icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                Text(item.label, style = MaterialTheme.typography.labelSmall, color = tint, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

private val Color0 = androidx.compose.ui.graphics.Color.Transparent
