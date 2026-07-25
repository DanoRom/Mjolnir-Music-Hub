package com.mjolnir.musicplayer.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Mjolnir audiophile palette — shared across Android and desktop.
 *
 *  - Jet Black      → app backgrounds
 *  - Midnight Blue  → primary surfaces / panels
 *  - Ferrari Red    → active states / highlights
 *  - Burgundy Red   → secondary accents / borders
 */
object MjolnirPalette {
    // Backgrounds
    val JetBlack = Color(0xFF0A0A0B)
    val JetBlackPure = Color(0xFF000000)

    // Primary surfaces / panels
    val MidnightBlue = Color(0xFF0F1A2E)
    val MidnightBlueLight = Color(0xFF16233D)

    // Active states / highlights
    val FerrariRed = Color(0xFFFF2800)

    // Secondary accents / borders
    val BurgundyRed = Color(0xFF7B1E2B)

    // Neutral text
    val TextPrimary = Color(0xFFF5F5F7)
    val TextSecondary = Color(0xFFB8BCC6)
    val Divider = Color(0xFF23283A)
}
