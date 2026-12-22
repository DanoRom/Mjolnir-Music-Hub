package com.mjolnir.musicplayer.library

import com.mjolnir.musicplayer.data.albumart.ArtWorker
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.entity.PlaylistEntity
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.data.metadata.LibraryScanner
import com.mjolnir.musicplayer.data.metadata.MediaSource
import com.mjolnir.musicplayer.data.metadata.nowMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A list of tracks the user can look at and play. */
sealed interface TrackList {
    data class All(val sort: Sort = Sort.TITLE) : TrackList
    data object Favorites : TrackList
    data object RecentlyPlayed : TrackList
    data object MostPlayed : TrackList
    data class Playlist(val id: Long) : TrackList
    data class Album(val id: Long) : TrackList
    data class Artist(val id: Long) : TrackList
    data class Genre(val id: Long) : TrackList
    data class Search(val text: String) : TrackList
}

enum class Sort(val label: String) {
    TITLE("Title"), ARTIST("Artist"), ADDED("Recently added"), PLAYS("Most played"), LENGTH("Longest first")
}

data class ScanState(
    val running: Boolean = false,
    val saved: Int = 0,
    val error: String? = null,
    /** False until one scan has finished, so "no music" is not shown too early. */
    val finishedOnce: Boolean = false,
)

class Library(
    db: MjolnirDatabase,
    source: MediaSource,
    private val artWorker: ArtWorker?,
    private val scope: CoroutineScope,
    private val fetchCovers: () -> Boolean = { true },
) {
    val dao = db.libraryDao()
    private val scanner = LibraryScanner(db, source)
    private var job: Job? = null

    private val _scan = MutableStateFlow(ScanState())
    val scan: StateFlow<ScanState> = _scan.asStateFlow()

    /** Goes up whenever library content changed and lists should reload. */
    private val _revision = MutableStateFlow(0)
    val revision: StateFlow<Int> = _revision.asStateFlow()

    /** Scans, then fills in missing covers. Call from the main thread. */
    fun refresh() {
        if (_scan.value.running) return
        job?.cancel() // cover search from an earlier refresh; it resumes below
        _scan.update { it.copy(running = true, saved = 0, error = null) }
        job = scope.launch(Dispatchers.Default) {
            val error = try {
                scanner.scan { saved ->
                    _scan.update { it.copy(saved = saved) }
                    changed()
                }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: e.toString()
            }
            _scan.update { it.copy(running = false, error = error, finishedOnce = true) }
            changed()
            artWorker?.run(online = fetchCovers()) { changed() }
        }
    }

    /** Ids of favourite tracks, kept in memory so hearts react instantly. */
    private val _favorites = MutableStateFlow<Set<Long>>(emptySet())
    val favorites: StateFlow<Set<Long>> = _favorites.asStateFlow()

    init { scope.launch { _favorites.value = dao.favoriteIds().toSet() } }

    fun toggleFavorite(trackId: Long) {
        val on = trackId !in _favorites.value
        _favorites.update { if (on) it + trackId else it - trackId }
        scope.launch {
            dao.setRating(trackId, if (on) 5 else 0)
            changed()
        }
    }

    suspend fun recordPlay(trackId: Long) {
        dao.recordPlay(trackId, nowMillis())
        changed()
    }

    suspend fun createPlaylist(name: String, trackIds: List<Long>): Long {
        val id = dao.insertPlaylist(PlaylistEntity(name = name, created_at = nowMillis()))
        if (trackIds.isNotEmpty()) dao.addToPlaylist(id, trackIds)
        changed()
        return id
    }

    suspend fun addToPlaylist(id: Long, trackIds: List<Long>): Int =
        trackIds.chunked(300).sumOf { dao.addToPlaylist(id, it) }.also { changed() }

    suspend fun removeFromPlaylist(id: Long, trackId: Long) { dao.removeFromPlaylist(id, trackId); changed() }
    suspend fun renamePlaylist(id: Long, name: String) { dao.renamePlaylist(id, name); changed() }
    suspend fun deletePlaylist(id: Long) { dao.deletePlaylist(id); changed() }

    /** Tracks in the order of [ids]; ones that no longer exist are left out. */
    suspend fun tracks(ids: List<Long>): List<TrackListItem> {
        val found = ids.distinct().chunked(500).flatMap { dao.tracksById(it) }.associateBy { it.trackId }
        return ids.mapNotNull(found::get)
    }

    private fun changed() = _revision.update { it + 1 }

    suspend fun count(list: TrackList): Int = when (list) {
        is TrackList.All -> dao.trackCount()
        TrackList.Favorites -> dao.favoriteIds().size
        TrackList.RecentlyPlayed, TrackList.MostPlayed -> dao.playedCount().coerceAtMost(HISTORY)
        is TrackList.Playlist -> dao.playlistTrackCount(list.id)
        is TrackList.Album -> dao.albumTrackCount(list.id)
        is TrackList.Artist -> dao.artistTrackCount(list.id)
        is TrackList.Genre -> dao.genreTrackCount(list.id)
        is TrackList.Search -> ftsQuery(list.text)?.let { dao.searchCount(it) } ?: 0
    }

    suspend fun page(list: TrackList, offset: Int, limit: Int): List<TrackListItem> = when (list) {
        is TrackList.All -> when (list.sort) {
            Sort.TITLE -> dao.tracks(limit, offset)
            Sort.ARTIST -> dao.tracksByArtist(limit, offset)
            Sort.ADDED -> dao.tracksByAdded(limit, offset)
            Sort.PLAYS -> dao.tracksByPlays(limit, offset)
            Sort.LENGTH -> dao.tracksByLength(limit, offset)
        }
        TrackList.Favorites -> dao.favorites(limit, offset)
        TrackList.RecentlyPlayed -> dao.recentlyPlayed(limit.coerceIn(0, (HISTORY - offset).coerceAtLeast(0)), offset)
        TrackList.MostPlayed -> dao.mostPlayed(limit.coerceIn(0, (HISTORY - offset).coerceAtLeast(0)), offset)
        is TrackList.Playlist -> dao.tracksOfPlaylist(list.id, limit, offset)
        is TrackList.Album -> dao.tracksOfAlbum(list.id, limit, offset)
        is TrackList.Artist -> dao.tracksOfArtist(list.id, limit, offset)
        is TrackList.Genre -> dao.tracksOfGenre(list.id, limit, offset)
        is TrackList.Search -> ftsQuery(list.text)?.let { dao.search(it, limit, offset) }.orEmpty()
    }

    private companion object {
        /** Length of the "recently" and "most played" lists. */
        const val HISTORY = 200
    }
}

/**
 * Turns typed text into an FTS prefix search ("led zep" finds "Led Zeppelin").
 * Operators and quotes are dropped so no input can be a syntax error.
 */
fun ftsQuery(text: String): String? =
    text.map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
        .split(' ').filter { it.isNotEmpty() }
        .joinToString(" ") { "${it.lowercase()}*" }
        .ifEmpty { null }
