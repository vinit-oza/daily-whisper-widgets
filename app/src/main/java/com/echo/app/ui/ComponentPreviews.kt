package com.echo.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.echo.app.ui.components.BarItem
import com.echo.app.ui.components.GlassBottomBar
import com.echo.app.ui.components.GlassButton
import com.echo.app.ui.components.GlassCard
import com.echo.app.ui.components.GlassChip
import com.echo.app.ui.components.GlassTextField
import com.echo.app.ui.components.GlassToggle
import com.echo.app.ui.theme.DevanagariFamily
import com.echo.app.ui.theme.EchoColors
import com.echo.app.ui.theme.EchoTheme
import com.echo.app.ui.theme.poetStyle
import com.echo.app.ui.theme.quoteStyle

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Preview(name = "Echo components", widthDp = 380, heightDp = 1000, showBackground = true, backgroundColor = 0xFF000000)
@Composable
fun ComponentsPreview() {
    EchoTheme {
        Column(
            Modifier.background(EchoColors.Black).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            GlassCard {
                Text("Where there is love there is life.", style = quoteStyle())
                Text("Sample", style = poetStyle())
            }
            GlassCard {
                Text("मन के हारे हार है, मन के जीते जीत।", style = quoteStyle(DevanagariFamily))
                Text("कबीर", style = poetStyle(DevanagariFamily))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Calm", selected = true, onClick = {})
                GlassChip("Low", selected = false, onClick = {})
                GlassChip("Hopeful", selected = false, onClick = {})
            }
            GlassTextField("", {}, placeholder = "Search")
            GlassToggle("Quote notification", checked = true, onCheckedChange = {}, description = "Daily at 7:00 AM")
            GlassToggle("Lock screen wallpaper", checked = false, onCheckedChange = {})
            GlassButton("Next", onClick = {}, prominent = true)
            GlassButton("Favourite", onClick = {})
            GlassBottomBar(
                items = listOf(
                    BarItem("Today", Icons.Filled.Home),
                    BarItem("Library", Icons.AutoMirrored.Filled.List),
                    BarItem("Reminders", Icons.Filled.Notifications),
                ),
                selectedIndex = 0,
                onSelect = {},
            )
        }
    }
}
