package com.mjolnir.musicplayer.platform

import android.Manifest
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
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

    override fun exists(uri: String): Boolean = bounds(uri) != null

    override fun save(albumId: Long, bytes: ByteArray): String {
        dir.mkdirs()
        val file = File(dir, "$albumId.jpg")
        file.writeBytes(bytes)
        return Uri.fromFile(file).toString()
    }

    /** Decodes at roughly [sizePx] instead of full size to save memory. */
    fun decode(uri: String, sizePx: Int): ImageBitmap? {
        val full = bounds(uri) ?: return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = Integer.highestOneBit((minOf(full.outWidth, full.outHeight) / sizePx).coerceAtLeast(1))
        }
        return context.contentResolver.openInputStream(Uri.parse(uri))
            ?.use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
    }

    private fun bounds(uri: String): BitmapFactory.Options? = runCatching {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it, null, options) }
        options.takeIf { it.outWidth > 0 && it.outHeight > 0 }
    }.getOrNull()
}
