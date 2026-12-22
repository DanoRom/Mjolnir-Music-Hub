package com.mjolnir.musicplayer.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.data.db.relation.PlaylistRow
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.library.Sort
import com.mjolnir.musicplayer.library.TrackList
import com.mjolnir.musicplayer.ui.components.Art
import com.mjolnir.musicplayer.ui.components.FilledAction
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.QuietAction
import com.mjolnir.musicplayer.ui.components.TextInput
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shows [Navigator.sheet] and [Navigator.message] above everything else. */
@Composable
fun SheetHost(graph: AppGraph) {
    val navigator = graph.navigator
    // Kept while the panel slides out, when navigator.sheet is already null.
    var shown by remember { mutableStateOf<Sheet?>(null) }
    navigator.sheet?.let { shown = it }

    AnimatedVisibility(navigator.sheet != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
                .clickable(remember { MutableInteractionSource() }, indication = null) { navigator.sheet = null }
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(navigator.sheet != null, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
            Column(
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(MjolnirPalette.MidnightBlue)
                    // Swallows taps so they do not close the panel.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 8.dp)
                        .size(40.dp, 4.dp).clip(CircleShape).background(MjolnirPalette.Divider)
                )
                when (val sheet = shown) {
                    is Sheet.TrackMenu -> TrackMenu(graph, sheet)
                    is Sheet.ListMenu -> ListMenu(graph, sheet.page)
                    is Sheet.AddToPlaylist -> PlaylistPicker(graph, sheet.tracks)
                    is Sheet.EnterName -> NameEntry(graph, sheet)
                    is Sheet.Confirm -> Confirmation(graph, sheet)
                    Sheet.SleepTimer -> SleepTimer(graph)
                    Sheet.SortOrder -> SortOrder(graph)
                    null -> Unit
                }
            }
        }
        val message = navigator.message
        LaunchedEffect(message) {
            if (message != null) {
                delay(2500)
                navigator.message = null
            }
        }
        if (message != null) {
            Text(
                message,
                Modifier.padding(bottom = 150.dp, start = 24.dp, end = 24.dp).clip(RoundedCornerShape(50))
                    .background(MjolnirPalette.TextPrimary).padding(horizontal = 20.dp, vertical = 11.dp),
                MjolnirPalette.JetBlack, 14.sp, fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun Entry(icon: ImageVector?, label: String, detail: String = "", active: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (active) MjolnirPalette.Highlight else MjolnirPalette.TextPrimary
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), if (active) color else MjolnirPalette.TextSecondary)
            Spacer(Modifier.width(18.dp))
        }
        Text(label, Modifier.weight(1f), color, 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (detail.isNotEmpty()) Text(detail, color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun Title(text: String) = Text(
    text, Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
    MjolnirPalette.TextPrimary, 19.sp, fontWeight = FontWeight.Bold,
)

@Composable
private fun TrackMenu(graph: AppGraph, sheet: Sheet.TrackMenu) {
    val track = sheet.track
    val navigator = graph.navigator
    val favorites by graph.library.favorites.collectAsState()
    fun done(message: String? = null) { navigator.sheet = null; navigator.message = message }

    Row(Modifier.padding(horizontal = 22.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Art(graph.art, track.albumArtUri, Modifier.size(56.dp).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(track.title, color = MjolnirPalette.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artistName.orEmpty(), color = MjolnirPalette.TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (track.trackId in favorites) {
        Entry(MjolnirIcons.Heart, "Remove from favorites", active = true) { graph.library.toggleFavorite(track.trackId); done() }
    } else {
        Entry(MjolnirIcons.HeartOutline, "Add to favorites") { graph.library.toggleFavorite(track.trackId); done() }
    }
    if (sheet.queueIndex == null) {
        Entry(MjolnirIcons.Next, "Play next") { graph.player.playNext(listOf(track)); done("Plays next") }
        Entry(MjolnirIcons.Playlist, "Add to queue") { graph.player.addToQueue(listOf(track)); done("Added to queue") }
    } else {
        Entry(MjolnirIcons.Close, "Remove from queue") { graph.player.remove(sheet.queueIndex); done() }
    }
    Entry(MjolnirIcons.Add, "Add to playlist") { navigator.sheet = Sheet.AddToPlaylist(listOf(track)) }
    if (sheet.playlistId != null) {
        Entry(MjolnirIcons.Close, "Remove from this playlist") {
            graph.scope.launch { graph.library.removeFromPlaylist(sheet.playlistId, track.trackId) }
            done()
        }
    }
    val albumId = track.albumId
    if (albumId != null) Entry(MjolnirIcons.Album, "Go to album", track.albumTitle.orEmpty().take(22)) {
        navigator.open(Page.Tracks(track.albumTitle.orEmpty(), track.artistName.orEmpty(), track.albumArtUri, TrackList.Album(albumId)))
    }
    val artistId = track.artistId
    if (artistId != null) Entry(MjolnirIcons.Artist, "Go to artist", track.artistName.orEmpty().take(22)) {
        navigator.open(Page.Tracks(track.artistName.orEmpty(), "", null, TrackList.Artist(artistId)))
    }
}

@Composable
private fun ListMenu(graph: AppGraph, page: Page.Tracks) {
    val navigator = graph.navigator
    Title(page.title)
    Entry(MjolnirIcons.Next, "Play next") {
        navigator.sheet = null
        graph.withTracks(page.list) { graph.player.playNext(it); navigator.message = "Plays next" }
    }
    Entry(MjolnirIcons.Playlist, "Add to queue") {
        navigator.sheet = null
        graph.withTracks(page.list) { graph.player.addToQueue(it); navigator.message = "Added to queue" }
    }
    Entry(MjolnirIcons.Add, "Add to playlist") { graph.withTracks(page.list) { navigator.sheet = Sheet.AddToPlaylist(it) } }
    val list = page.list
    if (list is TrackList.Playlist) {
        Entry(MjolnirIcons.Sort, "Rename") {
            navigator.sheet = Sheet.EnterName("Rename playlist", page.title, "Rename") { name ->
                graph.scope.launch {
                    graph.library.renamePlaylist(list.id, name)
                    navigator.back()
                    navigator.open(page.copy(title = name))
                }
            }
        }
        Entry(MjolnirIcons.Close, "Delete playlist") {
            navigator.sheet = Sheet.Confirm("Delete “${page.title}”? The songs stay in your library.", "Delete") {
                graph.scope.launch { graph.library.deletePlaylist(list.id) }
                navigator.back()
            }
        }
    }
}

@Composable
private fun PlaylistPicker(graph: AppGraph, tracks: List<TrackListItem>) {
    val navigator = graph.navigator
    val ids = tracks.map { it.trackId }
    val playlists by produceState<List<PlaylistRow>>(emptyList()) { value = graph.library.dao.playlists() }
    Title(if (tracks.size == 1) "Add to playlist" else "Add ${tracks.size} songs to playlist")
    Entry(MjolnirIcons.Add, "New playlist", active = true) {
        navigator.sheet = Sheet.EnterName("New playlist", "", "Create") { name ->
            graph.scope.launch {
                graph.library.createPlaylist(name, ids)
                navigator.message = "Added to $name"
            }
        }
    }
    playlists.forEach { playlist ->
        Entry(MjolnirIcons.Playlist, playlist.name, playlist.trackCount.toString()) {
            navigator.sheet = null
            graph.scope.launch {
                val added = graph.library.addToPlaylist(playlist.id, ids)
                navigator.message = if (added > 0) "Added to ${playlist.name}" else "Already in ${playlist.name}"
            }
        }
    }
}

@Composable
private fun NameEntry(graph: AppGraph, sheet: Sheet.EnterName) {
    var name by remember(sheet) { mutableStateOf(sheet.initial) }
    val submit = {
        if (name.isNotBlank()) {
            graph.navigator.sheet = null
            sheet.onDone(name.trim())
        }
    }
    Title(sheet.title)
    TextInput(name, { name = it.take(80) }, "Name", Modifier.padding(horizontal = 22.dp, vertical = 8.dp), focus = true, onDone = submit)
    Buttons(graph, sheet.action, submit)
}

@Composable
private fun Confirmation(graph: AppGraph, sheet: Sheet.Confirm) {
    Title(sheet.title)
    Buttons(graph, sheet.action) {
        graph.navigator.sheet = null
        sheet.onConfirm()
    }
}

@Composable
private fun Buttons(graph: AppGraph, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp), Arrangement.spacedBy(10.dp, Alignment.End)) {
        QuietAction("Cancel") { graph.navigator.sheet = null }
        FilledAction(action, onClick = onAction)
    }
}

@Composable
private fun SleepTimer(graph: AppGraph) {
    val sleepAt by graph.player.sleepAt.collectAsState()
    Title("Stop playing after")
    listOf(15, 30, 45, 60, 90).forEach { minutes ->
        Entry(MjolnirIcons.Sleep, "$minutes minutes") {
            graph.player.sleepIn(minutes)
            graph.navigator.sheet = null
            graph.navigator.message = "Music stops in $minutes minutes"
        }
    }
    if (sleepAt != null) Entry(MjolnirIcons.Close, "Turn off timer", active = true) {
        graph.player.sleepIn(null)
        graph.navigator.sheet = null
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun SortOrder(graph: AppGraph) {
    Title("Sort songs by")
    Sort.entries.forEach { sort ->
        Entry(null, sort.label, active = sort == graph.preferences.sort) {
            graph.preferences.chooseSort(sort)
            graph.navigator.sheet = null
        }
    }
}
