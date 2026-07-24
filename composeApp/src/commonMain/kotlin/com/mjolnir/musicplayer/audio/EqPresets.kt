package com.mjolnir.musicplayer.audio

/**
 * Curated, genre-optimized equalizer presets — shared by every platform.
 *
 * Gains are expressed in **decibels per band**, low → high frequency, on a
 * 10-band layout. Each backend resamples the curve to its own band count and
 * unit (Android millibels; the desktop biquad chain uses dB directly).
 *
 * Reference band centers (Hz):
 *   31 · 62 · 125 · 250 · 500 · 1k · 2k · 4k · 8k · 16k
 */
object EqPresets {

    /** Canonical 10-band center frequencies in Hz, for UI axis labelling. */
    val REFERENCE_BANDS_HZ = intArrayOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

    data class Preset(
        val name: String,
        /** Per-band gain in dB, low → high. */
        val gainsDb: FloatArray,
        /** Bass-boost strength 0..1000. */
        val bassBoost: Int,
    )

    val FLAT = Preset("Flat", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0)
    val ROCK = Preset("Rock", floatArrayOf(5f, 4f, 2f, 0f, -1f, -1f, 1f, 3f, 4f, 4f), 350)
    val HARD_ROCK = Preset("Hard Rock", floatArrayOf(6f, 5f, 3f, 1f, -2f, -2f, 1f, 4f, 5f, 5f), 500)
    val METAL = Preset("Metal", floatArrayOf(6f, 5f, 2f, -1f, -3f, -1f, 2f, 5f, 6f, 6f), 600)
    val BLUES = Preset("Blues", floatArrayOf(3f, 2f, 1f, 2f, 2f, 1f, 0f, -1f, -1f, 0f), 250)
    val JAZZ = Preset("Jazz", floatArrayOf(3f, 2f, 1f, 1f, -1f, -1f, 0f, 1f, 2f, 3f), 200)
    val CLASSIC_ROCK = Preset("Classic Rock", floatArrayOf(4f, 3f, 2f, 1f, 0f, 0f, 1f, 2f, 2f, 1f), 300)
    val POP = Preset("Pop", floatArrayOf(2f, 1f, 0f, 2f, 3f, 3f, 2f, 1f, 1f, 2f), 250)
    val ELECTRONIC = Preset("Electronic", floatArrayOf(6f, 5f, 2f, 0f, -1f, 1f, 1f, 2f, 4f, 5f), 700)
    val CLASSICAL = Preset("Classical", floatArrayOf(3f, 2f, 1f, 0f, 0f, 0f, -1f, -1f, 1f, 2f), 100)
    val BASS_BOOST = Preset("Bass Boost", floatArrayOf(8f, 7f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f), 800)

    val ALL: List<Preset> = listOf(
        FLAT, ROCK, HARD_ROCK, METAL, BLUES, JAZZ,
        CLASSIC_ROCK, POP, ELECTRONIC, CLASSICAL, BASS_BOOST,
    )
}
