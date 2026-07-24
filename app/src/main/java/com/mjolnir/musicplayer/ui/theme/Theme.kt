package com.mjolnir.musicplayer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

/**
 * Mjölnir is a dark-first, audiophile theme. The light scheme intentionally
 * mirrors the dark one — the brand is jet black regardless of system setting.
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
fun MjolnirTheme(
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MjolnirColorScheme,
        typography = MjolnirTypography,
        content = content,
    )
}
