package com.mjolnir.musicplayer.data.metadata

import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import java.io.File
import java.util.logging.Level
import java.util.logging.Logger

/** Finds music in the user's folders and reads its tags with jaudiotagger. */
class DesktopMediaSource(private val roots: () -> List<File>) : MediaSource {

    init { Logger.getLogger("org.jaudiotagger").level = Level.OFF }

    /** An unplugged drive must not empty the library, so all roots have to be there. */
    override fun isAvailable(): Boolean = roots().let { r -> r.isNotEmpty() && r.all { it.isDirectory } }

    override fun enumerate(): Sequence<MediaFileRef> = roots().asSequence()
        .flatMap { it.walkTopDown() }
        .filter { it.isFile && it.extension.lowercase() in PLAYABLE }
        .distinctBy { it.absolutePath }
        .map { file ->
            MediaFileRef(file.toURI().toString(), file.length(), file.lastModified()) { parse(file) }
        }

    private fun parse(file: File): ParsedTrack {
        val (codec, lossless) = codecOf(file.name)
        // Files with broken or missing tags are still listed, by file name.
        val audio = runCatching { AudioFileIO.read(file) }.getOrNull()
        val tag = audio?.tag
        val header = audio?.audioHeader
        fun field(key: FieldKey): String? =
            runCatching { tag?.getFirst(key) }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
        fun number(key: FieldKey): Int? = field(key)?.substringBefore('/')?.trim()?.toIntOrNull()

        val hasCover = runCatching { tag?.firstArtwork != null }.getOrDefault(false)
        val folderCover = COVER_NAMES.map { File(file.parentFile, it) }.firstOrNull { it.isFile }
        return ParsedTrack(
            title = field(FieldKey.TITLE) ?: file.nameWithoutExtension,
            artist = field(FieldKey.ARTIST),
            albumArtist = field(FieldKey.ALBUM_ARTIST),
            album = field(FieldKey.ALBUM),
            rawGenre = field(FieldKey.GENRE),
            trackNo = number(FieldKey.TRACK) ?: 0,
            discNo = number(FieldKey.DISC_NO) ?: 1,
            year = field(FieldKey.YEAR)?.take(4)?.toIntOrNull(),
            durationMs = (header?.trackLength ?: 0) * 1000L,
            bitrateKbps = runCatching { header?.bitRateAsNumber?.toInt() }.getOrNull() ?: 0,
            sampleRateHz = runCatching { header?.sampleRateAsNumber }.getOrNull() ?: 0,
            bitDepth = runCatching { header?.bitsPerSample }.getOrNull() ?: 0,
            codec = codec,
            isLossless = lossless,
            artUri = (if (hasCover) file else folderCover)?.toURI()?.toString(),
        )
    }

    companion object {
        /** Formats [com.mjolnir.musicplayer.player.PcmDecoder] can play. */
        val PLAYABLE = setOf("mp3", "flac", "ogg", "wav", "aiff", "aif")
        private val COVER_NAMES = listOf("cover.jpg", "folder.jpg", "front.jpg", "cover.png", "folder.png", "front.png")
    }
}
