package com.mjolnir.musicplayer.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mjolnir.musicplayer.Preferences
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.library.TrackList

enum class Tab(val label: String) {
    HOME("Home"), SONGS("Songs"), ALBUMS("Albums"), ARTISTS("Artists"),
    GENRES("Genres"), PLAYLISTS("Playlists"), EQ("Equalizer");

    companion object {
        /** Shown in the bar until the user changes it; Home links to the others. */
        val DEFAULT = listOf(HOME, SONGS, ALBUMS, PLAYLISTS, EQ)
    }
}

/** A screen opened on top of a tab. */
sealed interface Page {
    /** An album, artist, genre, playlist or other list of tracks. */
    data class Tracks(val title: String, val subtitle: String, val artUri: String?, val list: TrackList) : Page
    data object Settings : Page
}

/** A panel sliding up from the bottom. */
sealed interface Sheet {
    /** [playlistId] and [queueIndex] add the matching "remove" entry. */
    data class TrackMenu(val track: TrackListItem, val playlistId: Long? = null, val queueIndex: Int? = null) : Sheet
    data class ListMenu(val page: Page.Tracks) : Sheet
    data class AddToPlaylist(val tracks: List<TrackListItem>) : Sheet
    data class EnterName(val title: String, val initial: String, val action: String, val onDone: (String) -> Unit) : Sheet
    data class Confirm(val title: String, val action: String, val onConfirm: () -> Unit) : Sheet
    data object SleepTimer : Sheet
    data object SortOrder : Sheet
}

/** Where the user is. */
class Navigator(private val preferences: Preferences) {
    var tab by mutableStateOf(preferences.tabs.first())
        private set
    var playerOpen by mutableStateOf(false)
    var sheet by mutableStateOf<Sheet?>(null)
    /** Short feedback shown for a moment at the bottom. */
    var message by mutableStateOf<String?>(null)
    private val pages = mutableStateListOf<Page>()

    val page: Page? get() = pages.lastOrNull()
    val canGoBack: Boolean
        get() = sheet != null || playerOpen || pages.isNotEmpty() || tab != preferences.tabs.first()

    fun select(tab: Tab) {
        pages.clear()
        this.tab = tab
    }

    fun open(page: Page) {
        sheet = null
        playerOpen = false
        if (page != this.page) pages.add(page)
    }

    fun back() {
        when {
            sheet != null -> sheet = null
            playerOpen -> playerOpen = false
            pages.isNotEmpty() -> pages.removeAt(pages.lastIndex)
            else -> tab = preferences.tabs.first()
        }
    }
}
