package com.mjolnir.musicplayer.ui.equalizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mjolnir.musicplayer.R
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

/**
 * The Mjölnir Equalizer surface.
 *
 * Layout (top → bottom):
 *   • Header with the Mjölnir hammer, title, and DSP master toggle.
 *   • Horizontally-scrolling bank of per-band vertical faders.
 *   • Dedicated Bass Boost slider.
 *   • Horizontally-scrolling genre preset chips.
 *
 * Everything is painted from the audiophile palette: jet-black canvas,
 * midnight-blue panels, Ferrari-red highlights, burgundy borders.
 */
@Composable
fun EqualizerScreen(
    viewModel: EqualizerViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MjolnirPalette.JetBlack)
            .padding(16.dp),
    ) {
        Header(
            enabled = state.enabled,
            onEnabledChange = viewModel::onEnabledChange,
        )

        Spacer(Modifier.height(16.dp))

        BandPanel(state = state, onBandChange = viewModel::onBandChange)

        Spacer(Modifier.height(16.dp))

        BassBoostPanel(strength = state.bassBoost, onChange = viewModel::onBassBoostChange)

        Spacer(Modifier.height(16.dp))

        PresetPanel(
            presets = state.presetNames,
            selected = state.selectedPreset,
            onSelect = viewModel::onPresetSelected,
        )
    }
}

@Composable
private fun Header(enabled: Boolean, onEnabledChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mjolnir),
            contentDescription = "Mjölnir",
            tint = androidx.compose.ui.graphics.Color.Unspecified,
            modifier = Modifier.width(32.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = "EQUALIZER",
            color = MjolnirPalette.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = if (enabled) "DSP ON" else "DSP OFF",
            color = if (enabled) MjolnirPalette.FerrariRed else MjolnirPalette.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 8.dp),
        )
        Switch(
            checked = enabled,
            onCheckedChange = onEnabledChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MjolnirPalette.TextPrimary,
                checkedTrackColor = MjolnirPalette.FerrariRed,
                uncheckedThumbColor = MjolnirPalette.TextSecondary,
                uncheckedTrackColor = MjolnirPalette.MidnightBlueLight,
                uncheckedBorderColor = MjolnirPalette.BurgundyRed,
            ),
        )
    }
}

@Composable
private fun BandPanel(
    state: EqualizerUiState,
    onBandChange: (Int, Float) -> Unit,
) {
    Panel {
        if (state.bands.isEmpty()) {
            // Attach-pending / preview placeholder.
            Text(
                text = "Waiting for audio session…",
                color = MjolnirPalette.TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(24.dp),
            )
            return@Panel
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            state.bands.forEach { band ->
                VerticalFader(
                    gainDb = band.gainDb,
                    range = state.minDb..state.maxDb,
                    label = band.label,
                    onChange = { onBandChange(band.index, it) },
                    modifier = Modifier.height(240.dp),
                )
            }
        }
    }
}

@Composable
private fun BassBoostPanel(strength: Int, onChange: (Int) -> Unit) {
    Panel {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "BASS BOOST",
                    color = MjolnirPalette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "${strength / 10}%",
                    color = MjolnirPalette.FerrariRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(8.dp))
            Slider(
                value = strength.toFloat(),
                onValueChange = { onChange(it.toInt()) },
                valueRange = 0f..1000f,
                colors = SliderDefaults.colors(
                    thumbColor = MjolnirPalette.FerrariRed,
                    activeTrackColor = MjolnirPalette.FerrariRed,
                    inactiveTrackColor = MjolnirPalette.BurgundyRed,
                ),
            )
        }
    }
}

@Composable
private fun PresetPanel(
    presets: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
) {
    Column {
        Text(
            text = "PRESETS",
            color = MjolnirPalette.TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { name ->
                PresetChip(name = name, selected = name == selected, onClick = { onSelect(name) })
            }
        }
    }
}

@Composable
private fun PresetChip(name: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) MjolnirPalette.FerrariRed else MjolnirPalette.MidnightBlue
    val fg = if (selected) MjolnirPalette.JetBlack else MjolnirPalette.TextPrimary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, MjolnirPalette.BurgundyRed, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(text = name, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Midnight-blue panel with a burgundy hairline border — the app's surface unit. */
@Composable
private fun Panel(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(MjolnirPalette.MidnightBlue, MjolnirPalette.MidnightBlueLight),
                )
            )
            .border(1.dp, MjolnirPalette.BurgundyRed, RoundedCornerShape(14.dp)),
    ) { content() }
}
