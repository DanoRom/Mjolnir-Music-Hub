package com.mjolnir.musicplayer.data.albumart

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads and stores fetched cover art in app-private storage.
 *
 * Files are keyed by album id under `files/albumart/`, so a cached cover is a
 * stable local `file://` URI that Coil can render without re-hitting the network.
 */
@Singleton
class ArtCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    private val dir: File by lazy {
        File(context.filesDir, "albumart").apply { mkdirs() }
    }

    /** Returns the local URI string on success, or null on any failure. */
    fun download(url: String, albumId: Long): String? {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body ?: return null
            val out = File(dir, "album_$albumId.jpg")
            out.outputStream().use { sink -> body.byteStream().copyTo(sink) }
            return out.toURI().toString()
        }
    }
}
