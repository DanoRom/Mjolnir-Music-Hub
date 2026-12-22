package com.mjolnir.musicplayer.library

import com.mjolnir.musicplayer.data.albumart.ArtWorker
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.data.metadata.LibraryScanner
import com.mjolnir.musicplayer.data.metadata.MediaSource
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
    data object All : TrackList
    data class Album(val id: Long) : TrackList
    data class Artist(val id: Long) : TrackList
    data class Genre(val id: Long) : TrackList
    data class Search(val text: String) : TrackList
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
            artWorker?.run { changed() }
        }
    }

    private fun changed() = _revision.update { it + 1 }

    suspend fun count(list: TrackList): Int = when (list) {
        TrackList.All -> dao.trackCount()
        is TrackList.Album -> dao.albumTrackCount(list.id)
        is TrackList.Artist -> dao.artistTrackCount(list.id)
        is TrackList.Genre -> dao.genreTrackCount(list.id)
        is TrackList.Search -> ftsQuery(list.text)?.let { dao.searchCount(it) } ?: 0
    }

    suspend fun page(list: TrackList, offset: Int, limit: Int): List<TrackListItem> = when (list) {
        TrackList.All -> dao.tracks(limit, offset)
        is TrackList.Album -> dao.tracksOfAlbum(list.id, limit, offset)
        is TrackList.Artist -> dao.tracksOfArtist(list.id, limit, offset)
        is TrackList.Genre -> dao.tracksOfGenre(list.id, limit, offset)
        is TrackList.Search -> ftsQuery(list.text)?.let { dao.search(it, limit, offset) }.orEmpty()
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
