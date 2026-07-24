package com.mjolnir.musicplayer.data.metadata

import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.net.URI

/**
 * Desktop tag reader backed by jaudiotagger, which exposes richer technical
 * detail than Android's retriever — real sample rate, bit depth and a proper
 * lossless flag straight from the container.
 */
class JAudioTaggerReader : AudioTagReader {

    private val losslessExtensions = setOf("flac", "alac", "wav", "aiff", "aif", "dsf", "dff", "ape", "wv")

    override fun read(ref: MediaFileRef): ParsedTrack? {
        val file = File(URI(ref.contentUri))
        return try {
            val audio = AudioFileIO.read(file)
            val header = audio.audioHeader
            val tag = audio.tag

            fun field(key: FieldKey): String? =
                runCatching { tag?.getFirst(key)?.takeIf { it.isNotBlank() } }.getOrNull()

            val ext = file.extension.lowercase()
            val isLossless = header?.isLossless ?: (ext in losslessExtensions)

            ParsedTrack(
                contentUri = ref.contentUri,
                fileSize = ref.fileSize,
                dateModified = ref.dateModified,
                title = field(FieldKey.TITLE) ?: file.nameWithoutExtension,
                artist = field(FieldKey.ARTIST),
                albumArtist = field(FieldKey.ALBUM_ARTIST),
                album = field(FieldKey.ALBUM),
                rawGenre = field(FieldKey.GENRE),
                trackNo = field(FieldKey.TRACK)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 0,
                discNo = field(FieldKey.DISC_NO)?.substringBefore('/')?.trim()?.toIntOrNull() ?: 1,
                year = field(FieldKey.YEAR)?.take(4)?.toIntOrNull(),
                durationMs = (header?.trackLength ?: 0) * 1000L,
                bitrateKbps = runCatching { header?.bitRateAsNumber?.toInt() ?: 0 }.getOrDefault(0),
                sampleRateHz = runCatching { header?.sampleRateAsNumber ?: 0 }.getOrDefault(0),
                bitDepth = runCatching { header?.bitsPerSample ?: 0 }.getOrDefault(0),
                channels = if (header?.channels?.contains("1") == true) 1 else 2,
                codec = ext.uppercase(),
                isLossless = isLossless,
                hasEmbeddedArt = runCatching { tag?.firstArtwork != null }.getOrDefault(false),
            )
        } catch (e: Exception) {
            null // unreadable/corrupt file — skip, don't abort the scan
        }
    }
}
