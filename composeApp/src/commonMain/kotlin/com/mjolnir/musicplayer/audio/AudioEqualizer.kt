package com.mjolnir.musicplayer.audio

import kotlin.math.roundToInt

/**
 * Platform-agnostic contract for the DSP chain the UI drives.
 *
 * Android implements this over [android.media.audiofx.Equalizer] +
 * [android.media.audiofx.BassBoost]; the desktop implements it as a real
 * software biquad filter bank applied to the JVM audio stream. The UI never
 * knows which — it only ever speaks in **decibels** and a 0..1000 bass strength.
 */
interface AudioEqualizer {

    /** Number of usable bands on this backend. */
    val bandCount: Int

    /** [minDb, maxDb] the hardware/DSP supports, for slider bounds. */
    val rangeDb: ClosedFloatingPointRange<Float>

    /** Center frequency (Hz) of each band, for axis labels. */
    val centerFrequenciesHz: IntArray

    fun setEnabled(enabled: Boolean)

    /** Current per-band gains in dB, low → high. */
    fun currentGainsDb(): FloatArray

    /** Set one band's gain in dB. */
    fun setBandGainDb(band: Int, gainDb: Float)

    /** Bass-boost strength, 0..1000. */
    fun setBassBoost(strength: Int)

    /**
     * Apply a curated [EqPresets.Preset], resampling its fixed 10-band curve to
     * this backend's band count by nearest-band mapping.
     */
    fun applyPreset(preset: EqPresets.Preset) {
        val src = preset.gainsDb
        for (i in 0 until bandCount) {
            val srcIndex = if (bandCount <= 1) 0
            else (i.toFloat() / (bandCount - 1) * (src.size - 1)).roundToInt()
            setBandGainDb(i, src[srcIndex])
        }
        setBassBoost(preset.bassBoost)
    }

    fun release()
}
