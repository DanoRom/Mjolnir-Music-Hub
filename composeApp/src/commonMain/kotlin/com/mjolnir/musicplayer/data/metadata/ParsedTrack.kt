package com.mjolnir.musicplayer.data.metadata

/** Tags and technical facts of one audio file, before they enter the database. */
data class ParsedTrack(
    val title: String,
    val artist: String?,
    val albumArtist: String?,
    val album: String?,
    val rawGenre: String?,
    val trackNo: Int = 0,
    val discNo: Int = 1,
    val year: Int? = null,
    val durationMs: Long = 0,
    val bitrateKbps: Int = 0,
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val channels: Int = 2,
    val codec: String? = null,
    val isLossless: Boolean = false,
    /** Where this track's own cover may be found; checked later by the art worker. */
    val artUri: String? = null,
)

/** A file on the device. [parse] is only called when the file is new or changed. */
class MediaFileRef(
    val contentUri: String,
    val fileSize: Long,
    val dateModified: Long,
    val parse: () -> ParsedTrack?,
)

/** Where music comes from: MediaStore on Android, folders on desktop. */
interface MediaSource {
    /** False when the source cannot currently be read, so nothing gets removed. */
    fun isAvailable(): Boolean
    fun enumerate(): Sequence<MediaFileRef>
}

/** Codec label and whether it is lossless, from a file name. */
fun codecOf(fileName: String): Pair<String?, Boolean> {
    val ext = fileName.substringAfterLast('.', "").lowercase()
    if (ext.isEmpty()) return null to false
    return ext.uppercase() to (ext in setOf("flac", "wav", "aiff", "aif", "alac", "ape", "wv", "dsf", "dff"))
}
