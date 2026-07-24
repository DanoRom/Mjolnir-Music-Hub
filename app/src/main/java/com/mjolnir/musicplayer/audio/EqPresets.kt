package com.mjolnir.musicplayer.audio

/**
 * Curated, genre-optimized equalizer presets.
 *
 * Gains are expressed in **decibels per band**, low → high frequency, on a
 * 10-band layout (the de-facto standard center frequencies are listed below).
 * At apply-time these are scaled to the device's actual band count and to
 * millibels for Android's `Equalizer` effect.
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
        /** Bass-boost strength 0..1000 (Android `BassBoost` scale). */
        val bassBoost: Int,
    )

    val FLAT = Preset(
        name = "Flat",
        gainsDb = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
        bassBoost = 0,
    )

    /** Punchy low end and bright cymbals — the classic guitar-rock curve. */
    val ROCK = Preset(
        name = "Rock",
        gainsDb = floatArrayOf(5f, 4f, 2f, 0f, -1f, -1f, 1f, 3f, 4f, 4f),
        bassBoost = 350,
    )

    /** Scooped mids, aggressive lows/highs for high-gain guitar walls. */
    val HARD_ROCK = Preset(
        name = "Hard Rock",
        gainsDb = floatArrayOf(6f, 5f, 3f, 1f, -2f, -2f, 1f, 4f, 5f, 5f),
        bassBoost = 500,
    )

    /** V-curve pushed further — tight kick, screaming presence. */
    val METAL = Preset(
        name = "Metal",
        gainsDb = floatArrayOf(6f, 5f, 2f, -1f, -3f, -1f, 2f, 5f, 6f, 6f),
        bassBoost = 600,
    )

    /** Warm, mid-forward, gentle roll-off up top. */
    val BLUES = Preset(
        name = "Blues",
        gainsDb = floatArrayOf(3f, 2f, 1f, 2f, 2f, 1f, 0f, -1f, -1f, 0f),
        bassBoost = 250,
    )

    /** Natural, airy — a light smile that flatters acoustic timbres. */
    val JAZZ = Preset(
        name = "Jazz",
        gainsDb = floatArrayOf(3f, 2f, 1f, 1f, -1f, -1f, 0f, 1f, 2f, 3f),
        bassBoost = 200,
    )

    /** Vintage voicing — rolled highs, rounded lows. */
    val CLASSIC_ROCK = Preset(
        name = "Classic Rock",
        gainsDb = floatArrayOf(4f, 3f, 2f, 1f, 0f, 0f, 1f, 2f, 2f, 1f),
        bassBoost = 300,
    )

    /** Vocal-forward with a lifted top for modern productions. */
    val POP = Preset(
        name = "Pop",
        gainsDb = floatArrayOf(2f, 1f, 0f, 2f, 3f, 3f, 2f, 1f, 1f, 2f),
        bassBoost = 250,
    )

    /** Sub-heavy and crisp for synthetic material. */
    val ELECTRONIC = Preset(
        name = "Electronic",
        gainsDb = floatArrayOf(6f, 5f, 2f, 0f, -1f, 1f, 1f, 2f, 4f, 5f),
        bassBoost = 700,
    )

    /** Reference-flat with just a hair of air; preserves dynamics. */
    val CLASSICAL = Preset(
        name = "Classical",
        gainsDb = floatArrayOf(3f, 2f, 1f, 0f, 0f, 0f, -1f, -1f, 1f, 2f),
        bassBoost = 100,
    )

    /** Dedicated low-shelf lift for headphones that lack sub-bass. */
    val BASS_BOOST = Preset(
        name = "Bass Boost",
        gainsDb = floatArrayOf(8f, 7f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f),
        bassBoost = 800,
    )

    val ALL: List<Preset> = listOf(
        FLAT, ROCK, HARD_ROCK, METAL, BLUES, JAZZ,
        CLASSIC_ROCK, POP, ELECTRONIC, CLASSICAL, BASS_BOOST,
    )
}
