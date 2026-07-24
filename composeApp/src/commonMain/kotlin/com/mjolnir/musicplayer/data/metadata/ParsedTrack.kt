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

/** A file the scanner has located but not yet parsed. */
data class MediaFileRef(
    val contentUri: String,
    val fileSize: Long,
    val dateModified: Long,
)

/**
 * Platform tag reader. Android reads via `MediaMetadataRetriever`; desktop reads
 * via jaudiotagger. Both return the shared [ParsedTrack] shape.
 */
interface AudioTagReader {
    fun read(ref: MediaFileRef): ParsedTrack?
}

/** Platform file enumerator: MediaStore on Android, a filesystem walk on desktop. */
interface MediaSource {
    fun enumerate(): Sequence<MediaFileRef>
}
