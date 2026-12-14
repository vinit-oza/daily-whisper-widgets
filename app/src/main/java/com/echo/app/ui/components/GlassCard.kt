package com.echo.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.echo.app.ui.theme.glass

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val base = modifier.fillMaxWidth()
    val tappable = if (onClick != null) {
        base.pressScale(source, 0.98f)
            .glass()
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
    } else {
        base.glass()
    }
    Column(modifier = tappable.padding(20.dp), content = content)
}
