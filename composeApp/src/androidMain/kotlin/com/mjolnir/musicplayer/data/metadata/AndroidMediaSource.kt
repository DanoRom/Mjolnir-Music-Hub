package com.mjolnir.musicplayer.data.metadata

import android.content.Context
import android.net.Uri
import android.provider.MediaStore

/**
 * Enumerates the device's music via `MediaStore` — the OS already indexes file
 * locations, so this stays cheap even on huge libraries.
 */
class AndroidMediaSource(private val context: Context) : MediaSource {

    override fun enumerate(): Sequence<MediaFileRef> = sequence {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        context.contentResolver.query(collection, projection, selection, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = Uri.withAppendedPath(collection, id.toString())
                yield(MediaFileRef(uri.toString(), cursor.getLong(sizeCol), cursor.getLong(modCol)))
            }
        }
    }
}
