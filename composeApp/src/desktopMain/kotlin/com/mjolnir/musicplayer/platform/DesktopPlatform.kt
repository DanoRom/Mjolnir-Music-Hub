package com.mjolnir.musicplayer.platform

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.mjolnir.musicplayer.SettingsStore
import com.mjolnir.musicplayer.data.albumart.ArtStorage
import com.mjolnir.musicplayer.data.metadata.DesktopMediaSource
import org.jaudiotagger.audio.AudioFileIO
import org.jetbrains.skia.Image
import java.io.File
import java.net.URI
import java.util.Properties

/** Where the database, covers and settings live. */
val dataDir: File = File(System.getProperty("user.home"), ".mjolnir")

class DesktopSettings(private val file: File = File(dataDir, "settings.properties")) : SettingsStore {
    private val values = Properties().apply { if (file.isFile) file.inputStream().use(::load) }

    override fun get(key: String): String? = values.getProperty(key)

    @Synchronized
    override fun put(key: String, value: String) {
        values.setProperty(key, value)
        file.parentFile.mkdirs()
        file.outputStream().use { values.store(it, null) }
    }
}

class DesktopArt(private val dir: File = File(dataDir, "covers")) : ArtStorage {
    override fun exists(uri: String): Boolean = bytes(uri) != null

    override fun save(albumId: Long, bytes: ByteArray): String {
        dir.mkdirs()
        return File(dir, "$albumId.jpg").apply { writeBytes(bytes) }.toURI().toString()
    }

    fun decode(uri: String): ImageBitmap? = bytes(uri)?.let { Image.makeFromEncoded(it).toComposeImageBitmap() }

    /** [uri] is either an image or an audio file with a cover inside. */
    private fun bytes(uri: String): ByteArray? = runCatching {
        val file = File(URI(uri))
        if (file.extension.lowercase() in DesktopMediaSource.PLAYABLE) {
            AudioFileIO.read(file).tag?.firstArtwork?.binaryData
        } else {
            file.readBytes()
        }
    }.getOrNull()
}
