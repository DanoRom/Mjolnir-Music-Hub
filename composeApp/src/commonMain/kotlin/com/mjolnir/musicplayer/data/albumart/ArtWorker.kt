package com.mjolnir.musicplayer.data.albumart

import com.mjolnir.musicplayer.data.db.dao.LibraryDao
import com.mjolnir.musicplayer.data.db.entity.ArtState
import com.mjolnir.musicplayer.data.metadata.LibraryScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Platform side of cover art: checking local covers and storing downloads. */
interface ArtStorage {
    /** True if [uri] really leads to an image (many files simply have none). */
    fun exists(uri: String): Boolean
    /** Stores a downloaded cover and returns its URI. */
    fun save(albumId: Long, bytes: ByteArray): String
}

/**
 * Finds a cover for every album that has none: first the art that came with the
 * files, then MusicBrainz and the Cover Art Archive. The outcome is stored per
 * album, so work resumes where it stopped and failed lookups are not repeated.
 */
class ArtWorker(
    private val dao: LibraryDao,
    private val storage: ArtStorage,
    private val client: MusicBrainzClient,
) {
    /** With [online] off, only covers that came with the files are used. */
    suspend fun run(online: Boolean = true, onChanged: () -> Unit) {
        var afterId = 0L
        var failures = 0
        while (true) {
            val album = dao.albumsMissingArt(afterId, 1).firstOrNull() ?: return
            afterId = album.id

            val local = album.art_uri
            if (local != null && storage.exists(local)) {
                dao.setArt(album.id, local, ArtState.EMBEDDED)
                continue
            }
            if (!online) continue // stays "missing", in case it is allowed later
            val artist = dao.artistName(album.artist_id)
            if (artist == null || artist == LibraryScanner.UNKNOWN_ARTIST ||
                album.title == LibraryScanner.UNKNOWN_ALBUM
            ) {
                dao.setArt(album.id, null, ArtState.UNAVAILABLE)
                continue
            }
            try {
                val bytes = client.findCover(artist, album.title)
                if (bytes == null) {
                    dao.setArt(album.id, null, ArtState.UNAVAILABLE)
                } else {
                    dao.setArt(album.id, storage.save(album.id, bytes), ArtState.FETCHED)
                    onChanged()
                }
                failures = 0
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Probably offline. The album stays "missing" and is retried next time.
                if (++failures >= 3) return
            }
            delay(1_100) // MusicBrainz allows one request per second
        }
    }
}
