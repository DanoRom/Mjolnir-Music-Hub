package com.mjolnir.musicplayer.data.metadata

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.mjolnir.musicplayer.platform.audioPermission

/**
 * Reads the music Android has already indexed. Tags come straight from
 * MediaStore, so not a single file has to be opened, even for huge libraries.
 */
class AndroidMediaSource(private val context: Context) : MediaSource {

    override fun isAvailable(): Boolean =
        context.checkSelfPermission(audioPermission) == PackageManager.PERMISSION_GRANTED

    override fun enumerate(): Sequence<MediaFileRef> = sequence {
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        val columns = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DURATION)
            if (modern) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.BITRATE)
            }
        }
        val oldGenres = if (modern) emptyMap() else genresByTrack()

        context.contentResolver.query(
            COLLECTION, columns.toTypedArray(), "${MediaStore.Audio.Media.IS_MUSIC} != 0", null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                yield(
                    MediaFileRef(
                        contentUri = ContentUris.withAppendedId(COLLECTION, id).toString(),
                        fileSize = c.long(MediaStore.Audio.Media.SIZE),
                        dateModified = c.long(MediaStore.Audio.Media.DATE_MODIFIED),
                        // Called before the cursor moves on.
                        parse = { parse(c, oldGenres[id]) },
                    )
                )
            }
        }
    }

    private fun parse(c: Cursor, oldGenre: String?): ParsedTrack {
        val fileName = c.text(MediaStore.Audio.Media.DISPLAY_NAME).orEmpty()
        val (codec, lossless) = codecOf(fileName)
        val track = c.long(MediaStore.Audio.Media.TRACK).toInt() // DTTT: disc * 1000 + track
        return ParsedTrack(
            title = c.text(MediaStore.Audio.Media.TITLE) ?: fileName.substringBeforeLast('.').ifEmpty { "Untitled" },
            artist = c.text(MediaStore.Audio.Media.ARTIST),
            albumArtist = c.text(MediaStore.Audio.Media.ALBUM_ARTIST),
            album = c.text(MediaStore.Audio.Media.ALBUM),
            rawGenre = c.text(MediaStore.Audio.Media.GENRE) ?: oldGenre,
            trackNo = track % 1000,
            discNo = (track / 1000).coerceAtLeast(1),
            year = c.long(MediaStore.Audio.Media.YEAR).toInt().takeIf { it > 0 },
            durationMs = c.long(MediaStore.Audio.Media.DURATION),
            bitrateKbps = (c.long(MediaStore.Audio.Media.BITRATE) / 1000).toInt(),
            codec = codec,
            isLossless = lossless,
            artUri = "content://media/external/audio/albumart/${c.long(MediaStore.Audio.Media.ALBUM_ID)}",
        )
    }

    /** Before Android 11 genres are only available the other way round. */
    private fun genresByTrack(): Map<Long, String> {
        val result = HashMap<Long, String>()
        val genres = MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI
        context.contentResolver.query(
            genres, arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME), null, null, null,
        )?.use { g ->
            while (g.moveToNext()) {
                val name = g.getString(1) ?: continue
                val members = MediaStore.Audio.Genres.Members.getContentUri("external", g.getLong(0))
                context.contentResolver.query(
                    members, arrayOf(MediaStore.Audio.Genres.Members.AUDIO_ID), null, null, null,
                )?.use { m -> while (m.moveToNext()) result[m.getLong(0)] = name }
            }
        }
        return result
    }

    private fun Cursor.long(column: String): Long =
        getColumnIndex(column).takeIf { it >= 0 }?.let(::getLong) ?: 0L

    /** Null for missing tags; MediaStore reports those as "<unknown>". */
    private fun Cursor.text(column: String): String? =
        getColumnIndex(column).takeIf { it >= 0 }?.let(::getString)
            ?.trim()?.takeIf { it.isNotEmpty() && it != MediaStore.UNKNOWN_STRING }

    private companion object {
        val COLLECTION: Uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
}
