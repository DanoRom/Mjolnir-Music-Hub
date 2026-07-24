package com.mjolnir.musicplayer.data.metadata

/** Raw metadata extracted from a single audio file before DB normalization. */
data class ParsedTrack(
    val contentUri: String,
    val fileSize: Long,
    val dateModified: Long,
    val title: String,
    val artist: String?,
    val albumArtist: String?,
    val album: String?,
    val rawGenre: String?,
    val trackNo: Int,
    val discNo: Int,
    val year: Int?,
    val durationMs: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val codec: String?,
    val isLossless: Boolean,
    val hasEmbeddedArt: Boolean,
)
