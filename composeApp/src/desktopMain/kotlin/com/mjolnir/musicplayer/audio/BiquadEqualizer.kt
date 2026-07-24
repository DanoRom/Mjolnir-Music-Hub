package com.mjolnir.musicplayer.audio

/**
 * Desktop [AudioEqualizer] implemented as a real software biquad filter bank.
 *
 * There is no OS graphic-EQ effect on the JVM, so Mjölnir does the DSP itself: a
 * cascade of 10 peaking biquads (one per reference band) plus a dedicated
 * low-shelf for bass boost, per channel. [processFrame] is the hot path the
 * desktop audio pipeline calls for every stereo sample it plays.
 */
class BiquadEqualizer(private val sampleRate: Int = 44_100) : AudioEqualizer {

    private val freqs = EqPresets.REFERENCE_BANDS_HZ
    private val gains = FloatArray(freqs.size)
    private var bassStrength = 0
    private var enabled = true

    // One filter per band per channel (stereo), plus a bass low-shelf per channel.
    private val bandsL = Array(freqs.size) { Biquad() }
    private val bandsR = Array(freqs.size) { Biquad() }
    private val bassL = Biquad()
    private val bassR = Biquad()

    init { freqs.indices.forEach { recomputeBand(it) }; recomputeBass() }

    override val bandCount: Int get() = freqs.size
    override val rangeDb: ClosedFloatingPointRange<Float> = -15f..15f
    override val centerFrequenciesHz: IntArray get() = freqs

    override fun setEnabled(enabled: Boolean) { this.enabled = enabled }
    override fun currentGainsDb(): FloatArray = gains.copyOf()

    override fun setBandGainDb(band: Int, gainDb: Float) {
        if (band !in gains.indices) return
        gains[band] = gainDb.coerceIn(rangeDb.start, rangeDb.endInclusive)
        recomputeBand(band)
    }

    override fun setBassBoost(strength: Int) {
        bassStrength = strength.coerceIn(0, 1000)
        recomputeBass()
    }

    /**
     * Filter one stereo frame in place. Returns [left,right] with the full EQ +
     * bass chain applied — or the input untouched when the DSP is bypassed.
     */
    fun processFrame(left: Double, right: Double): DoubleArray {
        if (!enabled) return doubleArrayOf(left, right)
        var l = bassL.process(left)
        var r = bassR.process(right)
        for (i in bandsL.indices) {
            l = bandsL[i].process(l)
            r = bandsR[i].process(r)
        }
        return doubleArrayOf(l, r)
    }

    override fun release() {
        bandsL.forEach { it.reset() }; bandsR.forEach { it.reset() }
        bassL.reset(); bassR.reset()
    }

    private fun recomputeBand(i: Int) {
        val f = freqs[i].toDouble()
        val g = gains[i].toDouble()
        bandsL[i].setPeaking(sampleRate, f, g, Q)
        bandsR[i].setPeaking(sampleRate, f, g, Q)
    }

    private fun recomputeBass() {
        // Map 0..1000 strength onto a 0..+12 dB low-shelf at 120 Hz.
        val gainDb = bassStrength / 1000.0 * 12.0
        bassL.setLowShelf(sampleRate, BASS_FREQ, gainDb)
        bassR.setLowShelf(sampleRate, BASS_FREQ, gainDb)
    }

    private companion object {
        const val Q = 1.1              // moderate band overlap for a smooth response
        const val BASS_FREQ = 120.0
    }
}
