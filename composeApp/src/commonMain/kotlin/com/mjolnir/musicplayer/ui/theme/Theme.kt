package com.mjolnir.musicplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/** Dark on every platform, whatever the system setting. */
@Composable
fun MjolnirTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = MjolnirPalette.Highlight,
            onPrimary = MjolnirPalette.JetBlack,
            secondary = MjolnirPalette.HighlightDark,
            onSecondary = MjolnirPalette.TextPrimary,
            background = MjolnirPalette.JetBlack,
            onBackground = MjolnirPalette.TextPrimary,
            surface = MjolnirPalette.MidnightBlue,
            onSurface = MjolnirPalette.TextPrimary,
            surfaceVariant = MjolnirPalette.MidnightBlueLight,
            onSurfaceVariant = MjolnirPalette.TextSecondary,
            outline = MjolnirPalette.HighlightDark,
        ),
        typography = MjolnirTypography,
        content = content,
    )
}
