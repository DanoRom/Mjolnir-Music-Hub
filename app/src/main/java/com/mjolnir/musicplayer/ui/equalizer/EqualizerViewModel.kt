package com.mjolnir.musicplayer.ui.equalizer

import androidx.lifecycle.ViewModel
import com.mjolnir.musicplayer.audio.EqPresets
import com.mjolnir.musicplayer.audio.EqualizerController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Bridges the [EqualizerController] DSP with the Compose UI. Holds the render
 * state and forwards user gestures straight to the native effects for real-time
 * response.
 *
 * In the full app this is Hilt-injected with the controller bound to the active
 * playback session; the no-arg fallback lets it render in previews/tests.
 */
class EqualizerViewModel(
    private val controller: EqualizerController = EqualizerController(),
) : ViewModel() {

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    /** Rebuilds UI state from the controller after it attaches to a session. */
    fun syncFromController() {
        val gains = controller.currentGainsDb()
        val freqs = controller.centerFrequenciesHz
        val bands = gains.mapIndexed { i, g ->
            EqualizerUiState.Band(
                index = i,
                label = formatFreq(freqs.getOrElse(i) { 0 }),
                gainDb = g,
            )
        }
        _state.update {
            it.copy(
                bands = bands,
                minDb = controller.rangeDb.start,
                maxDb = controller.rangeDb.endInclusive,
                presetNames = EqPresets.ALL.map { p -> p.name },
            )
        }
    }

    fun onBandChange(index: Int, gainDb: Float) {
        controller.setBandGainDb(index, gainDb)
        _state.update { s ->
            s.copy(
                selectedPreset = null,   // manual edit clears the preset selection
                bands = s.bands.map { if (it.index == index) it.copy(gainDb = gainDb) else it },
            )
        }
    }

    fun onBassBoostChange(strength: Int) {
        controller.setBassBoost(strength)
        _state.update { it.copy(bassBoost = strength) }
    }

    fun onEnabledChange(enabled: Boolean) {
        controller.setEnabled(enabled)
        _state.update { it.copy(enabled = enabled) }
    }

    fun onPresetSelected(name: String) {
        val preset = EqPresets.ALL.firstOrNull { it.name == name } ?: return
        controller.applyPreset(preset)
        _state.update {
            it.copy(
                selectedPreset = name,
                bassBoost = preset.bassBoost,
                bands = it.bands.mapIndexed { i, band ->
                    band.copy(gainDb = controller.currentGainsDb().getOrElse(i) { band.gainDb })
                },
            )
        }
    }

    private fun formatFreq(hz: Int): String = when {
        hz <= 0 -> "--"
        hz >= 1000 -> "${hz / 1000}k"
        else -> hz.toString()
    }
}
