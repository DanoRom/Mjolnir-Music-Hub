package com.mjolnir.musicplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * Mjolnir is a dark-first, audiophile theme identical on every platform — the
 * brand is jet black regardless of the host OS light/dark setting.
 */
private val MjolnirColorScheme = darkColorScheme(
    primary = MjolnirPalette.FerrariRed,
    onPrimary = MjolnirPalette.TextPrimary,
    secondary = MjolnirPalette.BurgundyRed,
    onSecondary = MjolnirPalette.TextPrimary,
    tertiary = MjolnirPalette.MidnightBlueLight,
    background = MjolnirPalette.JetBlack,
    onBackground = MjolnirPalette.TextPrimary,
    surface = MjolnirPalette.MidnightBlue,
    onSurface = MjolnirPalette.TextPrimary,
    surfaceVariant = MjolnirPalette.MidnightBlueLight,
    onSurfaceVariant = MjolnirPalette.TextSecondary,
    outline = MjolnirPalette.BurgundyRed,
    error = MjolnirPalette.FerrariRed,
)

@Composable
fun MjolnirTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MjolnirColorScheme,
        typography = MjolnirTypography,
        content = content,
    )
}
