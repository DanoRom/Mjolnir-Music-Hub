package com.mjolnir.musicplayer.audio

import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * The equalizer every platform plays through: 10 peaking biquads plus a bass
 * low-shelf per channel, followed by a peak limiter so boosted bands cannot
 * clip the output.
 *
 * Doing the DSP in the app, instead of using a vendor audio effect, gives the
 * same 10 bands and the same sound on every phone and PC.
 *
 * Threading: setters may be called from the UI at any time. They only record
 * the wanted values and bump [revision]; filter coefficients are touched solely
 * by the audio thread, in [configure] and [beginBlock].
 */
class BiquadEqualizer(val spectrum: SpectrumTap = SpectrumTap()) : AudioEqualizer {

    private val freqs = EqPresets.REFERENCE_BANDS_HZ
    private val gains = FloatArray(freqs.size)
    @Volatile private var bassStrength = 0
    @Volatile private var enabled = true
    @Volatile private var preampDb = 0f
    @Volatile private var revision = 0

    // Audio-thread state.
    private var appliedRevision = -1
    private var sampleRate = 44_100
    private var channels = 2
    private var filters: Array<Array<Biquad>> = emptyArray() // [stage][channel]
    private var activeStages = IntArray(0)
    private var active = false
    private var limiterGain = 1.0
    private var preamp = 1.0
    private var limiterRelease = 0.0

    init { configure(sampleRate, channels) }

    override val bandCount: Int get() = freqs.size
    override val rangeDb: ClosedFloatingPointRange<Float> = -15f..15f
    override val centerFrequenciesHz: IntArray get() = freqs

    override fun setEnabled(enabled: Boolean) { this.enabled = enabled; revision++ }
    override fun currentGainsDb(): FloatArray = gains.copyOf()

    override fun setBandGainDb(band: Int, gainDb: Float) {
        if (band !in gains.indices) return
        gains[band] = gainDb.coerceIn(rangeDb.start, rangeDb.endInclusive)
        revision++
    }

    override fun setBassBoost(strength: Int) {
        bassStrength = strength.coerceIn(0, 1000)
        revision++
    }

    override fun setPreampDb(gainDb: Float) {
        preampDb = gainDb.coerceIn(-12f, 12f)
        revision++
    }

    /** Audio thread: a new stream (or a seek) starts; clears filter memory. */
    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        filters = Array(freqs.size + 1) { Array(channels) { Biquad() } }
        spectrum.configure(sampleRate)
        limiterGain = 1.0
        limiterRelease = 1.0 - exp(-1.0 / (sampleRate * RELEASE_SECONDS))
        appliedRevision = -1
        beginBlock()
    }

    /** Audio thread: call once per buffer to pick up changes made in the UI. */
    fun beginBlock() {
        val wanted = revision
        if (wanted == appliedRevision) return
        appliedRevision = wanted
        val stages = ArrayList<Int>()
        for (i in freqs.indices) {
            val gain = gains[i].toDouble()
            if (gain == 0.0 || freqs[i] >= sampleRate * 0.49) continue
            filters[i].forEach { it.setPeaking(sampleRate, freqs[i].toDouble(), gain, Q) }
            stages += i
        }
        if (bassStrength > 0) {
            val gain = bassStrength / 1000.0 * MAX_BASS_DB
            filters[freqs.size].forEach { it.setLowShelf(sampleRate, BASS_FREQ, gain) }
            stages += freqs.size
        }
        activeStages = stages.toIntArray()
        preamp = 10.0.pow(preampDb / 20.0)
        active = enabled && (stages.isNotEmpty() || preampDb != 0f)
        if (!active) limiterGain = 1.0
    }

    /**
     * Audio thread: filters one frame in place, one sample per channel in
     * -1..1. With the EQ off or flat the samples are left bit-exact.
     */
    fun processFrame(frame: DoubleArray) {
        if (!active) {
            spectrum.add(frame)
            return
        }
        var peak = 0.0
        for (ch in 0 until channels) {
            var x = frame[ch] * preamp
            for (stage in activeStages) x = filters[stage][ch].process(x)
            frame[ch] = x
            peak = maxOf(peak, abs(x))
        }
        limiterGain += (1.0 - limiterGain) * limiterRelease
        if (peak * limiterGain > CEILING) limiterGain = CEILING / peak
        for (ch in 0 until channels) frame[ch] *= limiterGain
        spectrum.add(frame)
    }

    override fun release() {}

    companion object {
        /** Combined level change of the given settings at [freq], for drawing the curve. */
        fun responseDb(freq: Double, gainsDb: List<Float>, bassBoost: Int, preampDb: Float): Double {
            val filter = Biquad()
            var total = preampDb.toDouble()
            gainsDb.forEachIndexed { i, gain ->
                if (gain != 0f) {
                    filter.setPeaking(CURVE_RATE, EqPresets.REFERENCE_BANDS_HZ[i].toDouble(), gain.toDouble(), Q)
                    total += filter.gainDbAt(freq, CURVE_RATE)
                }
            }
            if (bassBoost > 0) {
                filter.setLowShelf(CURVE_RATE, BASS_FREQ, bassBoost / 1000.0 * MAX_BASS_DB)
                total += filter.gainDbAt(freq, CURVE_RATE)
            }
            return total
        }

        private const val CURVE_RATE = 48_000
        private const val Q = 1.1               // moderate band overlap, smooth response
        private const val BASS_FREQ = 120.0
        private const val MAX_BASS_DB = 12.0
        private const val CEILING = 0.999
        private const val RELEASE_SECONDS = 0.15
    }
}
