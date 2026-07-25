package com.mjolnir.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

/**
 * The Mjolnir (Thor's Hammer) brand mark, drawn in code so it renders
 * identically on Android and desktop without any platform resource plumbing.
 *
 * Coordinates are authored in a 108×108 space and scaled to the given size,
 * mirroring the app's adaptive-icon vector.
 */
@Composable
fun MjolnirMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension / 108f
        fun x(v: Float) = v * s
        fun y(v: Float) = v * s

        // Hammer head (Ferrari red, burgundy edge)
        val head = Path().apply {
            moveTo(x(30f), y(26f)); lineTo(x(78f), y(26f))
            lineTo(x(82f), y(30f)); lineTo(x(82f), y(52f))
            lineTo(x(78f), y(56f)); lineTo(x(30f), y(56f))
            lineTo(x(26f), y(52f)); lineTo(x(26f), y(30f)); close()
        }
        drawPath(head, MjolnirPalette.FerrariRed)
        drawPath(head, MjolnirPalette.BurgundyRed, style = Stroke(width = 2f * s))

        // Faceplate accent (midnight blue)
        val face = Path().apply {
            moveTo(x(34f), y(32f)); lineTo(x(74f), y(32f))
            lineTo(x(74f), y(50f)); lineTo(x(34f), y(50f)); close()
        }
        drawPath(face, MjolnirPalette.MidnightBlue)

        // Rune notch (red diamond)
        val rune = Path().apply {
            moveTo(x(50f), y(34f)); lineTo(x(58f), y(42f))
            lineTo(x(50f), y(48f)); lineTo(x(48f), y(42f)); close()
        }
        drawPath(rune, MjolnirPalette.FerrariRed)

        // Handle (burgundy, tapered)
        val handle = Path().apply {
            moveTo(x(50f), y(56f)); lineTo(x(58f), y(56f))
            lineTo(x(56f), y(92f)); lineTo(x(52f), y(92f)); close()
        }
        drawPath(handle, MjolnirPalette.BurgundyRed)

        // Grip binding (red)
        val grip = Path().apply {
            moveTo(x(51f), y(78f)); lineTo(x(57f), y(78f))
            lineTo(x(57f), y(82f)); lineTo(x(51f), y(82f)); close()
        }
        drawPath(grip, MjolnirPalette.FerrariRed)
    }
}
