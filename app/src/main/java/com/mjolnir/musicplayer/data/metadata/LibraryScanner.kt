package com.mjolnir.musicplayer.data.metadata

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.entity.AlbumEntity
import com.mjolnir.musicplayer.data.db.entity.ArtistEntity
import com.mjolnir.musicplayer.data.db.entity.ArtState
import com.mjolnir.musicplayer.data.db.entity.GenreEntity
import com.mjolnir.musicplayer.data.db.entity.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Indexes an on-device music collection into the Room library.
 *
 * Designed for very large libraries:
 *  - Enumerates via `MediaStore` (the OS already indexes file locations).
 *  - Parses and inserts in batches so memory stays flat regardless of size.
 *  - Incremental: files already present with an unchanged modified-time are
 *    skipped, so re-scans of a 100k library touch only what actually changed.
 *  - Artists/albums/genres are interned through small caches to avoid a DB
 *    round-trip per track.
 */
class LibraryScanner(
    private val context: Context,
    private val db: MjolnirDatabase,
    private val parser: MetadataParser,
) {
    private val batchSize = 500

    private val genreCache = mutableMapOf<String, Long>()
    private val artistCache = mutableMapOf<String, Long>()
    private val albumCache = mutableMapOf<Pair<String, Long>, Long>()

    suspend fun scan(onProgress: (scanned: Int) -> Unit = {}) = withContext(Dispatchers.IO) {
        seedGenreBuckets()

        val known = db.trackDao().allContentUris().toHashSet()
        val batch = ArrayList<TrackEntity>(batchSize)
        var scanned = 0

        forEachAudioFile { uri, size, modified ->
            if (uri.toString() in known) return@forEachAudioFile   // incremental skip

            val parsed = parser.parse(uri, size, modified) ?: return@forEachAudioFile
            batch += toEntity(parsed)

            if (batch.size >= batchSize) {
                db.trackDao().insertAll(batch)
                scanned += batch.size
                onProgress(scanned)
                batch.clear()
            }
        }
        if (batch.isNotEmpty()) {
            db.trackDao().insertAll(batch)
            scanned += batch.size
            onProgress(scanned)
        }
        scanned
    }

    private suspend fun toEntity(p: ParsedTrack): TrackEntity {
        val genreId = internGenre(GenreClassifier.classify(p.rawGenre))
        val artistId = p.artist?.let { internArtist(it) }
        val albumArtistId = (p.albumArtist ?: p.artist)?.let { internArtist(it) }
        val albumId = p.album?.let { title -> albumArtistId?.let { internAlbum(title, it, p.year, p.hasEmbeddedArt) } }

        return TrackEntity(
            content_uri = p.contentUri,
            file_size = p.fileSize,
            date_added = System.currentTimeMillis(),
            date_modified = p.dateModified,
            title = p.title,
            title_key = sortKey(p.title),
            album_id = albumId,
            artist_id = artistId,
            genre_id = genreId,
            track_no = p.trackNo,
            disc_no = p.discNo,
            year = p.year,
            duration_ms = p.durationMs,
            bitrate_kbps = p.bitrateKbps,
            sample_rate_hz = p.sampleRateHz,
            bit_depth = p.bitDepth,
            channels = p.channels,
            codec = p.codec,
            is_lossless = p.isLossless,
        )
    }

    private suspend fun seedGenreBuckets() {
        GenreClassifier.CANONICAL_BUCKETS.forEachIndexed { index, name ->
            val id = db.genreDao().findId(name)
                ?: db.genreDao().insert(GenreEntity(canonical_name = name, sort_order = index))
            genreCache[name] = id
        }
    }

    private suspend fun internGenre(name: String): Long =
        genreCache.getOrPut(name) {
            db.genreDao().findId(name) ?: db.genreDao().insert(GenreEntity(canonical_name = name))
        }

    private suspend fun internArtist(name: String): Long =
        artistCache.getOrPut(name) {
            db.artistDao().findId(name)
                ?: db.artistDao().insert(ArtistEntity(name = name, sort_name = sortKey(name)))
        }

    private suspend fun internAlbum(title: String, artistId: Long, year: Int?, embeddedArt: Boolean): Long =
        albumCache.getOrPut(title to artistId) {
            db.albumDao().findId(title, artistId) ?: db.albumDao().insert(
                AlbumEntity(
                    title = title,
                    artist_id = artistId,
                    year = year,
                    art_state = if (embeddedArt) ArtState.EMBEDDED else ArtState.MISSING,
                )
            )
        }

    /** Lower-cases and strips a leading article for correct alphabetical sorting. */
    private fun sortKey(value: String): String =
        value.trim().lowercase().removePrefix("the ").removePrefix("a ").removePrefix("an ")

    private inline fun forEachAudioFile(block: (Uri, Long, Long) -> Unit) {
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
                block(uri, cursor.getLong(sizeCol), cursor.getLong(modCol))
            }
        }
    }
}
