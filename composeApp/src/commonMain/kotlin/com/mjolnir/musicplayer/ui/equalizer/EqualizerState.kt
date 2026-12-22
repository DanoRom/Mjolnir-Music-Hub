package com.mjolnir.musicplayer.ui.equalizer

/** Everything the equalizer screen shows. */
data class EqualizerUiState(
    val enabled: Boolean = true,
    val bands: List<Band> = emptyList(),
    val minDb: Float = -15f,
    val maxDb: Float = 15f,
    val preampDb: Float = 0f,
    val bassBoost: Int = 0, // 0..1000
    val presetNames: List<String> = emptyList(),
    /** Presets the user saved. */
    val customNames: List<String> = emptyList(),
    val selectedPreset: String? = null,
) {
    data class Band(val index: Int, val label: String, val gainDb: Float)
}
