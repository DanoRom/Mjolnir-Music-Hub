package com.mjolnir.musicplayer.data.metadata

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

/**
 * Reads tags + technical properties via the platform [MediaMetadataRetriever].
 * Lossless/bit-depth (not exposed for every codec) are inferred from the
 * container extension — enough to drive the Hi-Res / Lossless library badges.
 */
class AndroidTagReader(private val context: Context) : AudioTagReader {

    private val losslessExtensions = setOf("flac", "alac", "wav", "aiff", "aif", "dsf", "dff", "ape", "wv")

    override fun read(ref: MediaFileRef): ParsedTrack? {
        val uri = Uri.parse(ref.contentUri)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            fun meta(key: Int) = retriever.extractMetadata(key)

            val ext = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()?.takeIf { it.isNotEmpty() }
            val isLossless = ext in losslessExtensions
            val durationMs = meta(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val bitrate = meta(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull()?.div(1000) ?: 0

            ParsedTrack(
                contentUri = ref.contentUri,
                fileSize = ref.fileSize,
                dateModified = ref.dateModified,
                title = meta(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
                    ?: (uri.lastPathSegment?.substringBeforeLast('.') ?: "Unknown Track"),
                artist = meta(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                albumArtist = meta(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                album = meta(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                rawGenre = meta(MediaMetadataRetriever.METADATA_KEY_GENRE),
                trackNo = meta(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0,
                discNo = meta(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 1,
                year = meta(MediaMetadataRetriever.METADATA_KEY_YEAR)?.toIntOrNull(),
                durationMs = durationMs,
                bitrateKbps = bitrate,
                sampleRateHz = meta(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0,
                bitDepth = if (isLossless) 16 else 0,
                channels = 2,
                codec = ext?.uppercase(),
                isLossless = isLossless,
                hasEmbeddedArt = retriever.embeddedPicture != null,
            )
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }
}
