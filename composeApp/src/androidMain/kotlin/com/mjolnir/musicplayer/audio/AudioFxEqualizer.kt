package com.mjolnir.musicplayer.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlin.math.roundToInt

/**
 * Android [AudioEqualizer] backed by the native DSP effects
 * [android.media.audiofx.Equalizer] + [android.media.audiofx.BassBoost].
 *
 * Bind to the playback session's audio-session id so processing runs in the
 * system audio server. Gains are exchanged in dB and converted to the effects'
 * millibel unit internally.
 */
class AudioFxEqualizer(audioSessionId: Int) : AudioEqualizer {

    private val equalizer = Equalizer(PRIORITY, audioSessionId).apply { enabled = true }
    private val bassBoost = BassBoost(PRIORITY, audioSessionId).apply { enabled = true }

    override val bandCount: Int = equalizer.numberOfBands.toInt()

    override val rangeDb: ClosedFloatingPointRange<Float> =
        equalizer.bandLevelRange.let { (it[0] / 100f)..(it[1] / 100f) }

    override val centerFrequenciesHz: IntArray =
        IntArray(bandCount) { i -> equalizer.getCenterFreq(i.toShort()) / 1000 }

    override fun setEnabled(enabled: Boolean) {
        equalizer.enabled = enabled
        bassBoost.enabled = enabled
    }

    override fun currentGainsDb(): FloatArray =
        FloatArray(bandCount) { i -> equalizer.getBandLevel(i.toShort()) / 100f }

    override fun setBandGainDb(band: Int, gainDb: Float) {
        val clamped = gainDb.coerceIn(rangeDb.start, rangeDb.endInclusive)
        equalizer.setBandLevel(band.toShort(), (clamped * 100).roundToInt().toShort())
    }

    override fun setBassBoost(strength: Int) {
        bassBoost.setStrength(strength.coerceIn(0, 1000).toShort())
    }

    override fun release() {
        equalizer.release()
        bassBoost.release()
    }

    private companion object {
        const val PRIORITY = 10
    }
}
