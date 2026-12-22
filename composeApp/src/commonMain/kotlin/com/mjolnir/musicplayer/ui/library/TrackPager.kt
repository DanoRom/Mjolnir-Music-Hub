package com.mjolnir.musicplayer.ui.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.library.Library
import com.mjolnir.musicplayer.library.TrackList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Loads a track list page by page while it is scrolled. Only pages near the
 * visible rows are kept, whatever the size of the library.
 */
class TrackPager(
    private val library: Library,
    private val list: TrackList,
    private val scope: CoroutineScope,
) {
    /** Null until first known. */
    var count by mutableStateOf<Int?>(null)
        private set
    private val pages = mutableStateMapOf<Int, List<TrackListItem>>()
    private val loading = HashSet<Int>()

    suspend fun reload() {
        val newCount = library.count(list)
        // Refresh pages in place so visible rows don't flash empty.
        for (page in pages.keys.toList()) pages[page] = library.page(list, page * PAGE, PAGE)
        count = newCount
    }

    /** The row, if loaded. */
    fun peek(index: Int): TrackListItem? = pages[index / PAGE]?.getOrNull(index % PAGE)

    /** Call when a row becomes visible. */
    fun request(index: Int) {
        val page = index / PAGE
        if (page in pages || !loading.add(page)) return
        scope.launch {
            try {
                pages[page] = library.page(list, page * PAGE, PAGE)
                pages.keys.filter { it < page - KEEP || it > page + KEEP }.forEach { pages.remove(it) }
            } finally {
                loading.remove(page)
            }
        }
    }

    private companion object {
        const val PAGE = 100
        const val KEEP = 5
    }
}
