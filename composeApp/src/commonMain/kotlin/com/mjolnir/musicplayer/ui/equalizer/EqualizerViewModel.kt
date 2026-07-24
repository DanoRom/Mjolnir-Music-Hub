package com.mjolnir.musicplayer.ui.equalizer

import androidx.lifecycle.ViewModel
import com.mjolnir.musicplayer.audio.AudioEqualizer
import com.mjolnir.musicplayer.audio.EqPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Bridges an [AudioEqualizer] backend with the shared Compose UI. Identical on
 * every platform — only the injected backend differs.
 */
class EqualizerViewModel(
    private val equalizer: AudioEqualizer,
) : ViewModel() {

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    init { syncFromBackend() }

    /** Rebuilds UI state from the backend's current band layout and gains. */
    fun syncFromBackend() {
        val gains = equalizer.currentGainsDb()
        val freqs = equalizer.centerFrequenciesHz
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
                minDb = equalizer.rangeDb.start,
                maxDb = equalizer.rangeDb.endInclusive,
                presetNames = EqPresets.ALL.map { p -> p.name },
            )
        }
    }

    fun onBandChange(index: Int, gainDb: Float) {
        equalizer.setBandGainDb(index, gainDb)
        _state.update { s ->
            s.copy(
                selectedPreset = null,
                bands = s.bands.map { if (it.index == index) it.copy(gainDb = gainDb) else it },
            )
        }
    }

    fun onBassBoostChange(strength: Int) {
        equalizer.setBassBoost(strength)
        _state.update { it.copy(bassBoost = strength) }
    }

    fun onEnabledChange(enabled: Boolean) {
        equalizer.setEnabled(enabled)
        _state.update { it.copy(enabled = enabled) }
    }

    fun onPresetSelected(name: String) {
        val preset = EqPresets.ALL.firstOrNull { it.name == name } ?: return
        equalizer.applyPreset(preset)
        val gains = equalizer.currentGainsDb()
        _state.update { s ->
            s.copy(
                selectedPreset = name,
                bassBoost = preset.bassBoost,
                bands = s.bands.mapIndexed { i, band ->
                    band.copy(gainDb = gains.getOrElse(i) { band.gainDb })
                },
            )
        }
    }

    override fun onCleared() {
        equalizer.release()
    }

    private fun formatFreq(hz: Int): String = when {
        hz <= 0 -> "--"
        hz >= 1000 -> "${hz / 1000}k"
        else -> hz.toString()
    }
}
