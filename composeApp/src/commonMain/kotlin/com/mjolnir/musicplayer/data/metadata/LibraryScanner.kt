package com.mjolnir.musicplayer.data.metadata

import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.entity.AlbumEntity
import com.mjolnir.musicplayer.data.db.entity.ArtState
import com.mjolnir.musicplayer.data.db.entity.ArtistEntity
import com.mjolnir.musicplayer.data.db.entity.GenreEntity
import com.mjolnir.musicplayer.data.db.entity.TrackEntity

/**
 * Indexes a music collection into the Room library. Platform-agnostic: it is
 * handed a [MediaSource] (file enumerator) and an [AudioTagReader] (tag parser),
 * both provided per platform, and owns all the shared logic.
 *
 * Designed for very large libraries:
 *  - Parses and inserts in batches so memory stays flat regardless of size.
 *  - Incremental: files already present are skipped, so re-scans of a 100k
 *    library touch only what actually changed.
 *  - Artists/albums/genres are interned through caches to avoid a DB round-trip
 *    per track.
 */
class LibraryScanner(
    private val db: MjolnirDatabase,
    private val source: MediaSource,
    private val tagReader: AudioTagReader,
) {
    private val batchSize = 500

    private val genreCache = mutableMapOf<String, Long>()
    private val artistCache = mutableMapOf<String, Long>()
    private val albumCache = mutableMapOf<Pair<String, Long>, Long>()

    suspend fun scan(onProgress: (scanned: Int) -> Unit = {}): Int {
        seedGenreBuckets()

        val known = db.trackDao().allContentUris().toHashSet()
        val batch = ArrayList<TrackEntity>(batchSize)
        var scanned = 0

        for (ref in source.enumerate()) {
            if (ref.contentUri in known) continue          // incremental skip
            val parsed = tagReader.read(ref) ?: continue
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
        return scanned
    }

    private suspend fun toEntity(p: ParsedTrack): TrackEntity {
        val genreId = internGenre(GenreClassifier.classify(p.rawGenre))
        val artistId = p.artist?.let { internArtist(it) }
        val albumArtistId = (p.albumArtist ?: p.artist)?.let { internArtist(it) }
        val albumId = p.album?.let { title ->
            albumArtistId?.let { internAlbum(title, it, p.year, p.hasEmbeddedArt) }
        }

        return TrackEntity(
            content_uri = p.contentUri,
            file_size = p.fileSize,
            date_added = nowMillis(),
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
}

/** Wall-clock millis — provided per platform (no common `System` on KMP). */
expect fun nowMillis(): Long
