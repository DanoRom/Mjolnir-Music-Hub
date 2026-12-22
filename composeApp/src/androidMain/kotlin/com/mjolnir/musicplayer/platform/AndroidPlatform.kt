package com.mjolnir.musicplayer.platform

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.mjolnir.musicplayer.SettingsStore
import com.mjolnir.musicplayer.data.albumart.ArtStorage
import java.io.File

/** The permission for reading music on this Android version. */
val audioPermission: String =
    if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

class AndroidSettings(context: Context) : SettingsStore {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, value: String) = prefs.edit().putString(key, value).apply()
}

class AndroidArt(private val context: Context) : ArtStorage {
    private val dir = File(context.filesDir, "covers")

    override fun exists(uri: String): Boolean = read(uri)?.let(::bounds) != null

    override fun save(albumId: Long, bytes: ByteArray): String {
        dir.mkdirs()
        val file = File(dir, "$albumId.jpg")
        file.writeBytes(bytes)
        return Uri.fromFile(file).toString()
    }

    /** Decodes at roughly [sizePx] instead of full size to save memory. */
    fun decode(uri: String, sizePx: Int): ImageBitmap? {
        val bytes = read(uri) ?: return null
        val full = bounds(bytes) ?: return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = Integer.highestOneBit((minOf(full.outWidth, full.outHeight) / sizePx).coerceAtLeast(1))
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }

    private fun bounds(bytes: ByteArray): BitmapFactory.Options? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        return options.takeIf { it.outWidth > 0 && it.outHeight > 0 }
    }

    private fun read(uriText: String): ByteArray? {
        val uri = Uri.parse(uriText)
        val direct = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        if (direct != null && direct.isNotEmpty()) return direct
        // Android only looks at one song per album, so check a few more ourselves.
        val albumId = uri.lastPathSegment?.toLongOrNull() ?: return null
        return coverInsideSongs(albumId)
    }

    private fun coverInsideSongs(albumId: Long): ByteArray? = runCatching {
        val songs = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        context.contentResolver.query(
            songs, arrayOf(MediaStore.Audio.Media._ID),
            "${MediaStore.Audio.Media.ALBUM_ID} = ?", arrayOf(albumId.toString()), null,
        )?.use { cursor ->
            var tries = 0
            while (tries++ < 5 && cursor.moveToNext()) {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, ContentUris.withAppendedId(songs, cursor.getLong(0)))
                    retriever.embeddedPicture?.let { return@runCatching it }
                } catch (e: RuntimeException) {
                    // Unreadable file; try the next song.
                } finally {
                    retriever.release()
                }
            }
            null
        }
    }.getOrNull()
}
