package com.mjolnir.musicplayer.ui.equalizer

import com.mjolnir.musicplayer.SettingsStore
import com.mjolnir.musicplayer.audio.AudioEqualizer
import com.mjolnir.musicplayer.audio.EqPresets
import com.mjolnir.musicplayer.data.db.dao.EqPresetDao
import com.mjolnir.musicplayer.data.db.entity.EqPresetEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Connects the equalizer to its screen, remembers settings and custom presets. */
class EqualizerViewModel(
    private val equalizer: AudioEqualizer,
    private val settings: SettingsStore,
    private val presetDao: EqPresetDao,
    private val scope: CoroutineScope,
) {
    private var custom: List<EqPresets.Preset> = emptyList()
    private val _state = MutableStateFlow(EqualizerUiState(presetNames = EqPresets.ALL.map { it.name }))
    val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

    init {
        restore()
        showGains()
        scope.launch {
            presetDao.observeAll().collect { rows ->
                custom = rows.filter { !it.is_builtin }.map { it.toPreset() }
                _state.update { it.copy(customNames = custom.map(EqPresets.Preset::name)) }
            }
        }
    }

    fun onBandChange(index: Int, gainDb: Float) {
        // Whole and half decibels are easy to hit again.
        equalizer.setBandGainDb(index, (gainDb * 2).roundToInt() / 2f)
        showGains()
        _state.update { it.copy(selectedPreset = null) }
        save()
    }

    fun onPreampChange(gainDb: Float) {
        val rounded = (gainDb * 2).roundToInt() / 2f
        equalizer.setPreampDb(rounded)
        _state.update { it.copy(preampDb = rounded) }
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
        val preset = (custom + EqPresets.ALL).firstOrNull { it.name == name } ?: return
        equalizer.applyPreset(preset)
        showGains()
        _state.update { it.copy(selectedPreset = name, bassBoost = preset.bassBoost) }
        save()
    }

    /** False if [name] belongs to a built-in preset. */
    fun saveAs(name: String): Boolean {
        if (EqPresets.ALL.any { it.name.equals(name, ignoreCase = true) }) return false
        val s = _state.value
        val row = EqPresetEntity(
            name = name,
            band_gains_millibels = s.bands.joinToString(",") { (it.gainDb * 100).roundToInt().toString() },
            bass_boost_strength = s.bassBoost,
        )
        _state.update { it.copy(selectedPreset = name) }
        save()
        scope.launch { presetDao.upsert(row) }
        return true
    }

    fun delete(name: String) {
        _state.update { if (it.selectedPreset == name) it.copy(selectedPreset = null) else it }
        save()
        scope.launch { presetDao.delete(name) }
    }

    private fun EqPresetEntity.toPreset() = EqPresets.Preset(
        name,
        band_gains_millibels.split(',').map { (it.toFloatOrNull() ?: 0f) / 100f }.toFloatArray(),
        bass_boost_strength,
    )

    private fun showGains() {
        val gains = equalizer.currentGainsDb()
        _state.update {
            it.copy(
                bands = gains.mapIndexed { i, gain -> EqualizerUiState.Band(i, label(equalizer.centerFrequenciesHz[i]), gain) },
                minDb = equalizer.rangeDb.start,
                maxDb = equalizer.rangeDb.endInclusive,
            )
        }
    }

    private fun save() {
        val s = _state.value
        settings.put(
            KEY,
            listOf(
                s.enabled, s.bassBoost, s.selectedPreset.orEmpty().replace('|', ' '),
                s.bands.joinToString(",") { it.gainDb.toString() }, s.preampDb,
            ).joinToString("|"),
        )
    }

    private fun restore() {
        val parts = settings.get(KEY)?.split("|")?.takeIf { it.size >= 4 } ?: return
        val enabled = parts[0] == "true"
        val bass = parts[1].toIntOrNull() ?: 0
        val preamp = parts.getOrNull(4)?.toFloatOrNull() ?: 0f
        equalizer.setEnabled(enabled)
        equalizer.setBassBoost(bass)
        equalizer.setPreampDb(preamp)
        parts[3].split(",").forEachIndexed { i, gain -> equalizer.setBandGainDb(i, gain.toFloatOrNull() ?: 0f) }
        _state.update { it.copy(enabled = enabled, bassBoost = bass, preampDb = preamp, selectedPreset = parts[2].ifEmpty { null }) }
    }

    private fun label(hz: Int) = if (hz >= 1000) "${hz / 1000}k" else hz.toString()

    private companion object { const val KEY = "equalizer" }
}
