package com.mjolnir.musicplayer.ui.equalizer

import androidx.lifecycle.ViewModel
import com.mjolnir.musicplayer.SettingsStore
import com.mjolnir.musicplayer.audio.AudioEqualizer
import com.mjolnir.musicplayer.audio.EqPresets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Connects the equalizer to its screen and remembers its settings. */
class EqualizerViewModel(
    private val equalizer: AudioEqualizer,
    private val settings: SettingsStore,
) : ViewModel() {

    private val _state = MutableStateFlow(EqualizerUiState())
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    init {
        restore()
        syncFromBackend()
    }

    private fun save() {
        val s = _state.value
        settings.put(
            KEY,
            listOf(s.enabled, s.bassBoost, s.selectedPreset.orEmpty(), s.bands.joinToString(",") { it.gainDb.toString() })
                .joinToString("|"),
        )
    }

    private fun restore() {
        val parts = settings.get(KEY)?.split("|")?.takeIf { it.size == 4 } ?: return
        val enabled = parts[0] == "true"
        val bass = parts[1].toIntOrNull() ?: 0
        equalizer.setEnabled(enabled)
        equalizer.setBassBoost(bass)
        parts[3].split(",").forEachIndexed { i, gain -> equalizer.setBandGainDb(i, gain.toFloatOrNull() ?: 0f) }
        _state.update { it.copy(enabled = enabled, bassBoost = bass, selectedPreset = parts[2].ifEmpty { null }) }
    }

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
        save()
    }

    fun onBassBoostChange(strength: Int) {
        equalizer.setBassBoost(strength)
        _state.update { it.copy(bassBoost = strength, selectedPreset = null) }
        save()
    }

    fun onEnabledChange(enabled: Boolean) {
        equalizer.setEnabled(enabled)
        _state.update { it.copy(enabled = enabled) }
        save()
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
        save()
    }

    override fun onCleared() {
        equalizer.release()
    }

    private fun formatFreq(hz: Int): String = when {
        hz <= 0 -> "--"
        hz >= 1000 -> "${hz / 1000}k"
        else -> hz.toString()
    }

    private companion object { const val KEY = "equalizer" }
}
