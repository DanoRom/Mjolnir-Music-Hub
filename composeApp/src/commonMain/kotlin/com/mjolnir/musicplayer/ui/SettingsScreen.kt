package com.mjolnir.musicplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.GridSize
import com.mjolnir.musicplayer.ui.components.Chip
import com.mjolnir.musicplayer.ui.components.IconAction
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.library.icon
import com.mjolnir.musicplayer.ui.theme.Accent
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

@Composable
fun SettingsScreen(graph: AppGraph) {
    val preferences = graph.preferences
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(MjolnirIcons.Back, "Back", onClick = graph.navigator::back)
            Text("Settings", color = MjolnirPalette.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Heading("Color")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accent.entries.forEach { accent ->
                    val selected = accent == preferences.accent
                    Box(
                        Modifier.size(44.dp)
                            .border(2.dp, if (selected) MjolnirPalette.TextPrimary else Color.Transparent, CircleShape)
                            .padding(5.dp).clip(CircleShape).background(accent.color)
                            .clickable { preferences.chooseAccent(accent) }
                            .semantics { contentDescription = accent.label }
                    )
                }
            }

            Heading("Album covers")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GridSize.entries.forEach { size ->
                    Chip(size.label, size == preferences.gridSize) { preferences.chooseGridSize(size) }
                }
            }

            Heading("Display")
            Option("Compact song lists", "Fits more songs on the screen", preferences.compactRows, preferences::useCompactRows)
            Option("Live spectrum", "Moving bars while music plays", preferences.spectrum, preferences::showSpectrum)
            Option("Cover colors", "Tints the player to match the cover", preferences.coverColors, preferences::useCoverColors)

            Heading("Tabs")
            Text("The first one opens when you start Mjolnir. Hidden ones move to Home.", color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            (preferences.tabs + Tab.entries.filter { it !in preferences.tabs }).forEach { tab ->
                val visible = tab in preferences.tabs
                Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(tab.icon(), null, Modifier.size(22.dp), if (visible) MjolnirPalette.Highlight else MjolnirPalette.TextSecondary)
                    Spacer(Modifier.width(14.dp))
                    Text(tab.label, Modifier.weight(1f), MjolnirPalette.TextPrimary, 16.sp)
                    if (visible) {
                        IconAction(MjolnirIcons.Up, "Move ${tab.label} forward") { preferences.moveTab(tab, -1) }
                        IconAction(MjolnirIcons.Down, "Move ${tab.label} back") { preferences.moveTab(tab, 1) }
                    }
                    Toggle(visible) { preferences.showTab(tab, it) }
                }
            }

            Heading("Privacy")
            Option(
                "Find missing covers online", "Sends artist and album names to MusicBrainz",
                preferences.onlineCovers, preferences::allowOnlineCovers,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun Heading(text: String) = Text(
    text, Modifier.padding(top = 24.dp, bottom = 10.dp), MjolnirPalette.Highlight, 14.sp, fontWeight = FontWeight.Bold,
)

@Composable
private fun Option(title: String, detail: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MjolnirPalette.TextPrimary, fontSize = 16.sp)
            Text(detail, color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.width(12.dp))
        Toggle(on, onChange)
    }
}

@Composable
private fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) = Switch(
    on, onChange,
    colors = SwitchDefaults.colors(
        checkedThumbColor = MjolnirPalette.JetBlack, checkedTrackColor = MjolnirPalette.Highlight,
        uncheckedThumbColor = MjolnirPalette.TextSecondary, uncheckedTrackColor = MjolnirPalette.MidnightBlue,
        uncheckedBorderColor = MjolnirPalette.Divider,
    ),
)
