package com.mjolnir.musicplayer.data.metadata

import java.io.File

/**
 * Walks one or more root folders for audio files. This is the desktop analog of
 * Android's MediaStore — the typical entry point for the "import my PC music
 * library" flow, where a 100k-track collection lives on disk.
 */
class DesktopMediaSource(private val roots: List<File>) : MediaSource {

    private val audioExtensions = setOf(
        "mp3", "flac", "alac", "m4a", "aac", "ogg", "opus",
        "wav", "aiff", "aif", "wma", "ape", "wv", "dsf", "dff",
    )

    override fun enumerate(): Sequence<MediaFileRef> =
        roots.asSequence()
            .filter { it.isDirectory }
            .flatMap { it.walkTopDown() }
            .filter { it.isFile && it.extension.lowercase() in audioExtensions }
            .map { file ->
                MediaFileRef(
                    contentUri = file.toURI().toString(),
                    fileSize = file.length(),
                    dateModified = file.lastModified() / 1000, // seconds, to match Android
                )
            }
}
