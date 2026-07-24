package com.mjolnir.musicplayer.ui.equalizer

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import androidx.compose.foundation.Canvas
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlin.math.roundToInt

/**
 * A single audiophile-styled vertical EQ fader.
 *
 * The track is a burgundy rail; the portion from center (0 dB) up to the current
 * gain is filled with a Ferrari-red glow, and the thumb is a red cap. Dragging
 * anywhere on the fader sets the gain proportionally.
 *
 * @param gainDb   current gain
 * @param range    [minDb, maxDb] hardware bounds
 * @param label    frequency label under the fader (e.g. "1k")
 * @param onChange invoked continuously while dragging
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
        // Live gain read-out
        Text(
            text = "${if (gainDb >= 0) "+" else ""}${gainDb.roundToInt()}",
            color = if (gainDb == 0f) MjolnirPalette.TextSecondary else MjolnirPalette.FerrariRed,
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
                    // Tap-to-set as well as drag.
                    androidx.compose.foundation.gestures.detectTapGestures { pos ->
                        onChange(gainFromY(pos.y, size.height.toFloat(), range))
                    }
                },
        ) {
            val centerX = size.width / 2f
            val railWidth = 6.dp.toPx()

            // Background rail (burgundy)
            drawLine(
                color = MjolnirPalette.BurgundyRed,
                start = Offset(centerX, 0f),
                end = Offset(centerX, size.height),
                strokeWidth = railWidth,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )

            // 0 dB reference notch
            val zeroY = yFromGain(0f, size.height, range)
            drawLine(
                color = MjolnirPalette.Divider,
                start = Offset(centerX - 9.dp.toPx(), zeroY),
                end = Offset(centerX + 9.dp.toPx(), zeroY),
                strokeWidth = 1.dp.toPx(),
            )

            // Active fill from 0 dB to current gain (Ferrari-red glow)
            val thumbY = yFromGain(gainDb, size.height, range)
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(MjolnirPalette.FerrariRed, MjolnirPalette.BurgundyRed),
                ),
                start = Offset(centerX, zeroY),
                end = Offset(centerX, thumbY),
                strokeWidth = railWidth,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )

            // Thumb cap
            drawCircle(
                color = MjolnirPalette.FerrariRed,
                radius = 9.dp.toPx(),
                center = Offset(centerX, thumbY),
            )
            drawCircle(
                color = MjolnirPalette.TextPrimary,
                radius = 9.dp.toPx(),
                center = Offset(centerX, thumbY),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        Text(
            text = label,
            color = MjolnirPalette.TextSecondary,
            fontSize = 10.sp,
        )
    }
}

/** Map a gain value to a Y pixel (top = maxDb, bottom = minDb). */
private fun yFromGain(gain: Float, height: Float, range: ClosedFloatingPointRange<Float>): Float {
    val fraction = (gain - range.start) / (range.endInclusive - range.start)
    return height * (1f - fraction.coerceIn(0f, 1f))
}

/** Inverse of [yFromGain]: a touch Y back to a clamped gain value. */
private fun gainFromY(y: Float, height: Float, range: ClosedFloatingPointRange<Float>): Float {
    val fraction = (1f - (y / height)).coerceIn(0f, 1f)
    return range.start + fraction * (range.endInclusive - range.start)
}
