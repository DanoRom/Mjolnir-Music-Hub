package com.mjolnir.musicplayer.audio

/**
 * A backend-free [AudioEqualizer] that just holds gain state over the reference
 * 10-band layout. Used as a safe default and as the Android fallback when a
 * hardware audio-effect session isn't available (e.g. before playback starts or
 * on an emulator without the effect). The UI is fully functional against it.
 */
class InMemoryEqualizer : AudioEqualizer {
    private val gains = FloatArray(EqPresets.REFERENCE_BANDS_HZ.size)
    private var bass = 0
    private var enabled = true

    override val bandCount: Int get() = gains.size
    override val rangeDb: ClosedFloatingPointRange<Float> = -15f..15f
    override val centerFrequenciesHz: IntArray get() = EqPresets.REFERENCE_BANDS_HZ

    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun currentGainsDb(): FloatArray = gains.copyOf()

    override fun setBandGainDb(band: Int, gainDb: Float) {
        if (band in gains.indices) {
            gains[band] = gainDb.coerceIn(rangeDb.start, rangeDb.endInclusive)
        }
    }

    override fun setBassBoost(strength: Int) { bass = strength.coerceIn(0, 1000) }
    override fun release() {}
}
