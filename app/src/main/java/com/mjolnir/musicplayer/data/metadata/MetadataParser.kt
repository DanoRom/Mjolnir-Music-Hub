package com.mjolnir.musicplayer.data.metadata

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File

/**
 * Reads tags and technical properties out of an audio file.
 *
 * Uses the platform [MediaMetadataRetriever] for broad, dependency-free format
 * coverage. Lossless flags and bit depth (which the platform retriever does not
 * expose for every codec) are inferred from the container extension and the
 * reported bitrate/sample-rate — good enough to drive the "Hi-Res / Lossless"
 * badges in the library UI.
 */
class MetadataParser(private val context: Context) {

    private val losslessExtensions = setOf("flac", "alac", "wav", "aiff", "aif", "dsf", "dff", "ape", "wv")

    fun parse(uri: Uri, fileSize: Long, dateModified: Long): ParsedTrack? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)

            fun meta(key: Int): String? = retriever.extractMetadata(key)

            val ext = extensionOf(uri)
            val isLossless = ext in losslessExtensions
            val durationMs = meta(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val bitrate = meta(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.div(1000) ?: 0

            ParsedTrack(
                contentUri = uri.toString(),
                fileSize = fileSize,
                dateModified = dateModified,
                title = meta(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() } ?: fileNameFallback(uri),
                artist = meta(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                albumArtist = meta(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = meta(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                rawGenre = meta(MediaMetadataRetriever.METADATA_KEY_GENRE),
                trackNo = meta(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    ?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0,
                discNo = meta(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                    ?.substringBefore('/')?.trim()?.toIntOrNull() ?: 1,
                year = meta(MediaMetadataRetriever.METADATA_KEY_YEAR)?.toIntOrNull(),
                durationMs = durationMs,
                bitrateKbps = bitrate,
                sampleRateHz = meta(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0,
                bitDepth = if (isLossless) 16 else 0,   // refined by a deeper tag reader when available
                channels = 2,
                codec = ext?.uppercase(),
                isLossless = isLossless,
                hasEmbeddedArt = retriever.embeddedPicture != null,
            )
        } catch (e: Exception) {
            null // unreadable/corrupt file — skip, don't abort the whole scan
        } finally {
            retriever.release()
        }
    }

    private fun extensionOf(uri: Uri): String? =
        uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.isNotEmpty() }

    private fun fileNameFallback(uri: Uri): String =
        File(uri.path ?: "").nameWithoutExtension.ifBlank { "Unknown Track" }
}
