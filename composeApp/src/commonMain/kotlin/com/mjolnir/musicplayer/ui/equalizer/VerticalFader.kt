package com.mjolnir.musicplayer.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlin.math.roundToInt

/**
 * A single audiophile-styled vertical EQ fader (shared across platforms).
 *
 * Burgundy rail, a Ferrari-red active fill from the 0 dB reference to the
 * current gain, a red thumb cap, and a live gain read-out. Drag or tap anywhere
 * on the rail to set the gain.
 */
@Composable
fun VerticalFader(
    gainDb: Float,
    range: ClosedFloatingPointRange<Float>,
    label: String,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "${if (gainDb >= 0) "+" else ""}${gainDb.roundToInt()}",
            color = if (gainDb == 0f) MjolnirPalette.TextSecondary else MjolnirPalette.Highlight,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Canvas(
            modifier = Modifier
                .width(30.dp)
                .weight(1f)
                .padding(vertical = 4.dp)
                .pointerInput(range) {
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        onChange(gainFromY(change.position.y, size.height.toFloat(), range))
                    }
                }
                .pointerInput(range) {
                    detectTapGestures { pos ->
                        onChange(gainFromY(pos.y, size.height.toFloat(), range))
                    }
                },
        ) {
            val centerX = size.width / 2f
            val railWidth = 6.dp.toPx()

            drawLine(
                color = MjolnirPalette.HighlightDark,
                start = Offset(centerX, 0f),
                end = Offset(centerX, size.height),
                strokeWidth = railWidth,
                cap = StrokeCap.Round,
            )

            val zeroY = yFromGain(0f, size.height, range)
            drawLine(
                color = MjolnirPalette.Divider,
                start = Offset(centerX - 9.dp.toPx(), zeroY),
                end = Offset(centerX + 9.dp.toPx(), zeroY),
                strokeWidth = 1.dp.toPx(),
            )

            val thumbY = yFromGain(gainDb, size.height, range)
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(MjolnirPalette.Highlight, MjolnirPalette.HighlightDark),
                ),
                start = Offset(centerX, zeroY),
                end = Offset(centerX, thumbY),
                strokeWidth = railWidth,
                cap = StrokeCap.Round,
            )

            drawCircle(MjolnirPalette.Highlight, radius = 9.dp.toPx(), center = Offset(centerX, thumbY))
            drawCircle(
                color = MjolnirPalette.TextPrimary,
                radius = 9.dp.toPx(),
                center = Offset(centerX, thumbY),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        Text(text = label, color = MjolnirPalette.TextSecondary, fontSize = 10.sp)
    }
}

private fun yFromGain(gain: Float, height: Float, range: ClosedFloatingPointRange<Float>): Float {
    val fraction = (gain - range.start) / (range.endInclusive - range.start)
    return height * (1f - fraction.coerceIn(0f, 1f))
}

private fun gainFromY(y: Float, height: Float, range: ClosedFloatingPointRange<Float>): Float {
    val fraction = (1f - (y / height)).coerceIn(0f, 1f)
    return range.start + fraction * (range.endInclusive - range.start)
}
