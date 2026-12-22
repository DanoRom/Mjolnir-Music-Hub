package com.mjolnir.musicplayer.data.metadata

import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.entity.AlbumEntity
import com.mjolnir.musicplayer.data.db.entity.ArtistEntity
import com.mjolnir.musicplayer.data.db.entity.GenreEntity
import com.mjolnir.musicplayer.data.db.entity.TrackEntity
import com.mjolnir.musicplayer.data.db.relation.KnownTrack

/**
 * Brings the database in line with a [MediaSource]: adds new files, re-reads
 * changed ones and drops files that are gone. Unchanged files are not opened,
 * and rows are written in batches so memory stays flat on huge libraries.
 */
class LibraryScanner(private val db: MjolnirDatabase, private val source: MediaSource) {

    private val dao = db.libraryDao()
    private val genres = HashMap<String, Long>()
    private val artists = HashMap<String, Long>()
    private val albums = HashMap<Pair<String, Long>, Long>()

    /** Returns how many tracks were added or updated. */
    suspend fun scan(onBatch: suspend (saved: Int) -> Unit = {}): Int {
        if (!source.isAvailable()) return 0
        genres.clear(); artists.clear(); albums.clear()
        GenreClassifier.CANONICAL_BUCKETS.forEachIndexed { order, name ->
            genres[name] = dao.genreId(name)
                ?: dao.insertGenre(GenreEntity(canonical_name = name, sort_order = order))
        }

        // Whatever is left in here at the end no longer exists on the device.
        val known = dao.knownTracks().associateByTo(HashMap()) { it.uri }
        val batch = ArrayList<TrackEntity>(BATCH)
        var saved = 0
        val scanTime = nowMillis()

        suspend fun flush() {
            if (batch.isEmpty()) return
            dao.saveTracks(batch.toList())
            saved += batch.size
            batch.clear()
            onBatch(saved)
        }

        for (ref in source.enumerate()) {
            val existing = known.remove(ref.contentUri)
            if (existing != null && existing.modified == ref.dateModified) continue
            val parsed = ref.parse() ?: continue
            batch += toEntity(ref, parsed, existing, scanTime)
            if (batch.size >= BATCH) flush()
        }
        flush()

        if (known.isNotEmpty()) {
            known.values.map { it.id }.chunked(BATCH).forEach { dao.deleteTracks(it) }
            onBatch(saved)
        }
        dao.deleteEmptyAlbums()
        return saved
    }

    private suspend fun toEntity(ref: MediaFileRef, p: ParsedTrack, old: KnownTrack?, now: Long): TrackEntity {
        val artist = p.artist ?: p.albumArtist ?: UNKNOWN_ARTIST
        val album = p.album ?: UNKNOWN_ALBUM
        val albumArtist = p.albumArtist ?: artist
        return TrackEntity(
            id = old?.id ?: 0L,
            // What the user did with a track survives edits to its file.
            play_count = old?.plays ?: 0,
            last_played = old?.lastPlayed ?: 0L,
            rating = old?.rating ?: 0,
            content_uri = ref.contentUri,
            file_size = ref.fileSize,
            date_added = old?.added ?: now,
            date_modified = ref.dateModified,
            title = p.title,
            title_key = sortKey(p.title),
            search_text = "${p.title} $artist $album",
            album_id = albumId(album, artistId(albumArtist), p),
            artist_id = artistId(artist),
            genre_id = genres.getValue(GenreClassifier.classify(p.rawGenre)),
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

    private suspend fun artistId(name: String): Long = artists.getOrPut(name) {
        dao.artistId(name) ?: dao.insertArtist(ArtistEntity(name = name, sort_name = sortKey(name)))
    }

    private suspend fun albumId(title: String, artistId: Long, p: ParsedTrack): Long =
        albums.getOrPut(title to artistId) {
            dao.albumId(title, artistId) ?: dao.insertAlbum(
                AlbumEntity(title = title, artist_id = artistId, year = p.year, art_uri = p.artUri)
            )
        }

    private fun sortKey(value: String): String =
        value.trim().lowercase().removePrefix("the ").removePrefix("a ").removePrefix("an ")

    companion object {
        const val UNKNOWN_ARTIST = "Unknown artist"
        const val UNKNOWN_ALBUM = "Unknown album"
        private const val BATCH = 500
    }
}

/** Wall-clock milliseconds. */
expect fun nowMillis(): Long
