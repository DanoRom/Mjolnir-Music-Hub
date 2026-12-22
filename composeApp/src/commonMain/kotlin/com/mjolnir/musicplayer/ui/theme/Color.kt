package com.mjolnir.musicplayer.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** A highlight colour the user can pick, with its darker companion. */
enum class Accent(val label: String, val color: Color, val dark: Color) {
    FERRARI("Ferrari", Color(0xFFFF2800), Color(0xFF7B1E2B)),
    ROSE("Rose", Color(0xFFFF5C7A), Color(0xFF74213A)),
    AMBER("Amber", Color(0xFFFFB020), Color(0xFF6B4312)),
    BIFROST("Bifrost", Color(0xFF2FD6A3), Color(0xFF145446)),
    LIGHTNING("Lightning", Color(0xFF4DB5FF), Color(0xFF1B4470)),
    AESIR("Aesir", Color(0xFFB08CFF), Color(0xFF46307A)),
}

/** Colours of the app. Reading [Highlight] in a composable follows the user's choice. */
object MjolnirPalette {
    var accent by mutableStateOf(Accent.FERRARI)

    /** Active states and highlights. */
    val Highlight: Color get() = accent.color
    /** Borders and inactive tracks. */
    val HighlightDark: Color get() = accent.dark

    val JetBlack = Color(0xFF0A0A0B)
    val MidnightBlue = Color(0xFF0F1A2E)
    val MidnightBlueLight = Color(0xFF1A2944)

    /** The hammer keeps the brand colours whatever the accent. */
    val FerrariRed = Color(0xFFFF2800)
    val BurgundyRed = Color(0xFF7B1E2B)

    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFA9B0C0)
    val Divider = Color(0xFF26314A)
}
