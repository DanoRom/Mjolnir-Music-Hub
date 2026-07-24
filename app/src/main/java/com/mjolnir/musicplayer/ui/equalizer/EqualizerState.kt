package com.mjolnir.musicplayer.ui.equalizer

/** Immutable snapshot the Equalizer UI renders from. */
data class EqualizerUiState(
    val enabled: Boolean = true,
    val bands: List<Band> = emptyList(),
    val minDb: Float = -15f,
    val maxDb: Float = 15f,
    val bassBoost: Int = 0,          // 0..1000
    val presetNames: List<String> = emptyList(),
    val selectedPreset: String? = null,
) {
    data class Band(
        val index: Int,
        val label: String,           // e.g. "125", "1k", "16k"
        val gainDb: Float,
    )
}
