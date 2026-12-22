package com.mjolnir.musicplayer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mjolnir.musicplayer.library.TrackList

enum class Tab(val label: String) {
    SONGS("Songs"), ALBUMS("Albums"), ARTISTS("Artists"), GENRES("Genres"), EQ("EQ")
}

/** An opened album, artist or genre. */
data class Detail(val title: String, val subtitle: String, val artUri: String?, val list: TrackList)

/** Where the user is: a tab, details opened on top of it, and the player sheet. */
class Navigator {
    var tab by mutableStateOf(Tab.SONGS)
        private set
    var playerOpen by mutableStateOf(false)
    private val details = mutableStateListOf<Detail>()

    val detail: Detail? get() = details.lastOrNull()
    val canGoBack: Boolean get() = playerOpen || details.isNotEmpty() || tab != Tab.SONGS

    fun select(tab: Tab) {
        details.clear()
        this.tab = tab
    }

    fun open(detail: Detail) { details.add(detail) }

    fun back() {
        when {
            playerOpen -> playerOpen = false
            details.isNotEmpty() -> details.removeAt(details.lastIndex)
            else -> tab = Tab.SONGS
        }
    }
}
