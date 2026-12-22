package com.mjolnir.musicplayer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.geometry.Offset
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

/** Thor's hammer. The launcher icon, `ic_mjolnir_foreground.xml`, uses the same shapes. */
@Composable
fun MjolnirMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val factor = size.minDimension / 108f
        scale(factor, pivot = Offset.Zero) {
            SHAPES.forEach { (path, color) -> drawPath(path, color) }
        }
    }
}

private val SHAPES: List<Pair<Path, Color>> = listOf(
    "M47,56h14v38h-14z" to MjolnirPalette.BurgundyRed,                                  // handle
    "M47,64l14,5v5l-14,-5zM47,76l14,5v5l-14,-5z" to MjolnirPalette.TextSecondary,       // leather wrap
    "M44,93h20v5l-4,5h-12l-4,-5z" to MjolnirPalette.FerrariRed,                         // pommel
    "M18,10h72l12,12v24l-12,12h-72l-12,-12v-24z" to MjolnirPalette.FerrariRed,          // head
    "M6,22l12,-12v48l-12,-12zM102,22l-12,-12v48l12,-12z" to MjolnirPalette.BurgundyRed, // bevelled ends
    "M57,14l-16,22h11l-3,18l18,-24h-12z" to MjolnirPalette.JetBlack,                    // lightning
).map { (data, color) -> PathParser().parsePathString(data).toPath() to color }
