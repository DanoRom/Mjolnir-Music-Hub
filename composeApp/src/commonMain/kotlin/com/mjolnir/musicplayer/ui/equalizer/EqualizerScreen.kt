package com.mjolnir.musicplayer.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.ui.Sheet
import com.mjolnir.musicplayer.ui.components.Chip
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.QuietAction
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlin.math.pow

@Composable
fun EqualizerScreen(graph: AppGraph) {
    val model = graph.eq
    val state by model.state.collectAsState()
    val navigator = graph.navigator
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.enabled) state.selectedPreset ?: "Your own setting" else "Off",
                Modifier.weight(1f), MjolnirPalette.TextSecondary, 15.sp,
            )
            Switch(
                state.enabled, model::onEnabledChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MjolnirPalette.JetBlack, checkedTrackColor = MjolnirPalette.Highlight,
                    uncheckedThumbColor = MjolnirPalette.TextSecondary, uncheckedTrackColor = MjolnirPalette.MidnightBlue,
                    uncheckedBorderColor = MjolnirPalette.Divider,
                ),
            )
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
            (state.customNames + state.presetNames).forEach { name ->
                Chip(name, name == state.selectedPreset) { model.onPresetSelected(name) }
            }
        }
        val dim = Modifier.alpha(if (state.enabled) 1f else 0.45f)
        Panel(dim) {
            ResponseCurve(state, Modifier.fillMaxWidth().height(110.dp).padding(horizontal = 14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                state.bands.forEach { band ->
                    VerticalFader(
                        band.gainDb, state.minDb..state.maxDb, band.label,
                        onChange = { model.onBandChange(band.index, it) },
                        modifier = Modifier.weight(1f).height(230.dp),
                    )
                }
            }
        }
        Panel(dim) {
            Level("Bass boost", "${state.bassBoost / 10}%", state.bassBoost.toFloat(), 0f..1000f) { model.onBassBoostChange(it.toInt()) }
            Level("Preamp", decibels(state.preampDb), state.preampDb, -12f..12f, model::onPreampChange)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietAction("Save as preset", MjolnirIcons.Add) {
                navigator.sheet = Sheet.EnterName("Save as preset", "", "Save") { name ->
                    navigator.message = if (model.saveAs(name)) "Saved $name" else "$name is a built-in preset"
                }
            }
            val selected = state.selectedPreset
            if (selected != null && selected in state.customNames) {
                QuietAction("Delete preset") {
                    navigator.sheet = Sheet.Confirm("Delete the preset “$selected”?", "Delete") { model.delete(selected) }
                }
            }
        }
    }
}

private fun decibels(value: Float) = (if (value > 0) "+" else "") + value + " dB"

/** What the current settings do to the sound, from 20 Hz to 20 kHz. */
@Composable
private fun ResponseCurve(state: EqualizerUiState, modifier: Modifier) {
    val points = remember(state.bands, state.bassBoost, state.preampDb) {
        val gains = state.bands.map { it.gainDb }
        FloatArray(96) { i ->
            BiquadEqualizer.responseDb(20.0 * 1000.0.pow(i / 95.0), gains, state.bassBoost, state.preampDb).toFloat()
        }
    }
    Canvas(modifier) {
        fun y(db: Float) = size.height * (0.5f - db.coerceIn(-20f, 20f) / 40f)
        for (db in listOf(-12f, 0f, 12f)) {
            drawLine(MjolnirPalette.Divider, Offset(0f, y(db)), Offset(size.width, y(db)), 1.dp.toPx())
        }
        val line = Path()
        points.forEachIndexed { i, db ->
            val x = size.width * i / points.lastIndex
            if (i == 0) line.moveTo(x, y(db)) else line.lineTo(x, y(db))
        }
        val area = Path().apply {
            addPath(line)
            lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(area, Brush.verticalGradient(listOf(MjolnirPalette.Highlight.copy(alpha = 0.4f), MjolnirPalette.Highlight.copy(alpha = 0f))))
        drawPath(line, MjolnirPalette.Highlight, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Level(label: String, shown: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = MjolnirPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f).width(8.dp))
            Text(shown, color = MjolnirPalette.Highlight, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value, onChange, valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MjolnirPalette.Highlight, activeTrackColor = MjolnirPalette.Highlight,
                inactiveTrackColor = MjolnirPalette.HighlightDark,
            ),
        )
    }
}

@Composable
private fun Panel(modifier: Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(MjolnirPalette.MidnightBlue, MjolnirPalette.MidnightBlueLight)))
            .border(1.dp, MjolnirPalette.Divider, shape).padding(vertical = 14.dp),
        Arrangement.spacedBy(8.dp),
    ) { content() }
}
