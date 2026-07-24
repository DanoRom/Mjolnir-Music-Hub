package com.mjolnir.musicplayer.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import kotlin.math.roundToInt

/**
 * Wraps Android's native DSP audio effects into a single, UI-friendly controller.
 *
 * Backed by [android.media.audiofx.Equalizer] (multi-band graphic EQ) and
 * [android.media.audiofx.BassBoost] (dedicated low-end lift). Both are bound to
 * the playback session's audio-session id so the processing runs in the system
 * audio server, not on the app's main thread.
 *
 * All gains are exchanged with the UI in **decibels**; this class converts to
 * the effects' native **millibel** unit internally.
 */
class EqualizerController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    /** Number of hardware bands (device-dependent, commonly 5). */
    val bandCount: Int get() = equalizer?.numberOfBands?.toInt() ?: 0

    /** [minDb, maxDb] range supported by the hardware, for slider bounds. */
    var rangeDb: ClosedFloatingPointRange<Float> = -15f..15f
        private set

    /** Center frequency (Hz) of each hardware band, for axis labels. */
    val centerFrequenciesHz: IntArray
        get() = IntArray(bandCount) { i ->
            (equalizer?.getCenterFreq(i.toShort()) ?: 0) / 1000  // µHz → Hz
        }

    /**
     * Attach to a playback session. Call once the audio session id is known
     * (e.g. from ExoPlayer's `audioSessionId`). Safe to call again on a new id.
     */
    fun attach(audioSessionId: Int) {
        release()
        equalizer = Equalizer(PRIORITY, audioSessionId).apply {
            enabled = true
            val range = bandLevelRange            // [min, max] in millibels
            rangeDb = (range[0] / 100f)..(range[1] / 100f)
        }
        bassBoost = BassBoost(PRIORITY, audioSessionId).apply {
            enabled = true
        }
    }

    fun setEnabled(enabled: Boolean) {
        equalizer?.enabled = enabled
        bassBoost?.enabled = enabled
    }

    /** Current per-band gains in dB, low → high. */
    fun currentGainsDb(): FloatArray {
        val eq = equalizer ?: return FloatArray(0)
        return FloatArray(eq.numberOfBands.toInt()) { i ->
            eq.getBandLevel(i.toShort()) / 100f
        }
    }

    /** Set a single band's gain in dB. */
    fun setBandGainDb(band: Int, gainDb: Float) {
        val eq = equalizer ?: return
        val clamped = gainDb.coerceIn(rangeDb.start, rangeDb.endInclusive)
        eq.setBandLevel(band.toShort(), (clamped * 100).roundToInt().toShort())
    }

    /** Bass-boost strength, 0..1000. */
    fun setBassBoost(strength: Int) {
        bassBoost?.setStrength(strength.coerceIn(0, 1000).toShort())
    }

    /**
     * Apply a curated preset. The preset's fixed 10-band curve is resampled to
     * the hardware band count by nearest-band mapping, so a 5-band device still
     * gets a faithful rendering of the intended shape.
     */
    fun applyPreset(preset: EqPresets.Preset) {
        val eq = equalizer ?: return
        val hwBands = eq.numberOfBands.toInt()
        val src = preset.gainsDb
        for (i in 0 until hwBands) {
            val srcIndex = if (hwBands == 1) 0
            else (i.toFloat() / (hwBands - 1) * (src.size - 1)).roundToInt()
            setBandGainDb(i, src[srcIndex])
        }
        setBassBoost(preset.bassBoost)
    }

    fun release() {
        equalizer?.release(); equalizer = null
        bassBoost?.release(); bassBoost = null
    }

    private companion object {
        const val PRIORITY = 10   // effect priority relative to other apps
    }
}
