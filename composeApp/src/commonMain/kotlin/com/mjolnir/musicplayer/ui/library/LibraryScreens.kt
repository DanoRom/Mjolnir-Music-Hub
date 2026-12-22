package com.mjolnir.musicplayer.ui.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.data.db.relation.AlbumRow
import com.mjolnir.musicplayer.data.db.relation.ArtistRow
import com.mjolnir.musicplayer.data.db.relation.GenreRow
import com.mjolnir.musicplayer.data.db.relation.PlaylistRow
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.library.Sort
import com.mjolnir.musicplayer.library.TrackList
import com.mjolnir.musicplayer.ui.Page
import com.mjolnir.musicplayer.ui.Sheet
import com.mjolnir.musicplayer.ui.Tab
import com.mjolnir.musicplayer.ui.components.Art
import com.mjolnir.musicplayer.ui.components.FastScroller
import com.mjolnir.musicplayer.ui.components.FilledAction
import com.mjolnir.musicplayer.ui.components.IconAction
import com.mjolnir.musicplayer.ui.components.Message
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.QuietAction
import com.mjolnir.musicplayer.ui.components.SectionTitle
import com.mjolnir.musicplayer.ui.components.TextInput
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How the app gets at music on this platform, and what to offer the user. */
class LibraryAccess(
    val granted: Boolean,
    /** Shown when access is missing or no music was found. */
    val message: String,
    val actionLabel: String,
    val onAction: () -> Unit,
)

// ---------------------------------------------------------------- Home

private class HomeContent(
    val total: Int,
    val recent: List<TrackListItem>,
    val most: List<TrackListItem>,
    val added: List<TrackListItem>,
)

@Composable
fun HomeScreen(graph: AppGraph, access: LibraryAccess) {
    val library = graph.library
    val revision by library.revision.collectAsState()
    val favorites by library.favorites.collectAsState()
    val content by produceState<HomeContent?>(null, revision) {
        value = HomeContent(
            library.dao.trackCount(),
            library.page(TrackList.RecentlyPlayed, 0, SHELF),
            library.page(TrackList.MostPlayed, 0, SHELF),
            library.page(TrackList.All(Sort.ADDED), 0, SHELF),
        )
    }
    val home = content ?: return
    if (home.total == 0) return NoMusic(graph, access)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        item {
            Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Tile("Shuffle all", songs(home.total), MjolnirIcons.Shuffle, Modifier.weight(1f), strong = true, onClick = graph::shuffleAll)
                    Tile("Favorites", songs(favorites.size), MjolnirIcons.Heart, Modifier.weight(1f)) {
                        graph.navigator.open(Page.Tracks("Favorites", "", null, TrackList.Favorites))
                    }
                }
                // Whatever is not in the tab bar stays one tap away.
                val hidden = Tab.entries.filter { it !in graph.preferences.tabs && it != Tab.HOME }
                hidden.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { tab ->
                            Tile(tab.label, "", tab.icon(), Modifier.weight(1f)) { graph.navigator.select(tab) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        shelf(graph, "Recently played", home.recent, TrackList.RecentlyPlayed)
        shelf(graph, "Most played", home.most, TrackList.MostPlayed)
        shelf(graph, "Recently added", home.added, TrackList.All(Sort.ADDED))
    }
}

private const val SHELF = 20

private fun androidx.compose.foundation.lazy.LazyListScope.shelf(
    graph: AppGraph, title: String, tracks: List<TrackListItem>, list: TrackList,
) {
    if (tracks.isEmpty()) return
    item(key = title) {
        Column {
            SectionTitle(title, action = "See all") { graph.navigator.open(Page.Tracks(title, "", null, list)) }
            Spacer(Modifier.height(8.dp))
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(tracks) { index, track ->
                    Column(Modifier.width(132.dp).clip(RoundedCornerShape(12.dp)).clickable { graph.play(list, index) }) {
                        Art(graph.art, track.albumArtUri, Modifier.size(132.dp).clip(RoundedCornerShape(12.dp)), sizePx = 400)
                        Spacer(Modifier.height(7.dp))
                        TwoLines(track.title, track.artistName.orEmpty())
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(label: String, detail: String, icon: ImageVector, modifier: Modifier, strong: Boolean = false, onClick: () -> Unit) {
    val colors = if (strong) listOf(MjolnirPalette.Highlight, MjolnirPalette.HighlightDark)
    else listOf(MjolnirPalette.MidnightBlueLight, MjolnirPalette.MidnightBlue)
    val text = if (strong) MjolnirPalette.JetBlack else MjolnirPalette.TextPrimary
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(colors)).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp).height(52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(26.dp), if (strong) MjolnirPalette.JetBlack else MjolnirPalette.Highlight)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, color = text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (detail.isNotEmpty()) Text(detail, color = text.copy(alpha = 0.8f), fontSize = 12.sp, maxLines = 1)
        }
    }
}

fun Tab.icon(): ImageVector = when (this) {
    Tab.HOME -> MjolnirIcons.Home
    Tab.SONGS -> MjolnirIcons.Song
    Tab.ALBUMS -> MjolnirIcons.Album
    Tab.ARTISTS -> MjolnirIcons.Artist
    Tab.GENRES -> MjolnirIcons.Genre
    Tab.PLAYLISTS -> MjolnirIcons.Playlist
    Tab.EQ -> MjolnirIcons.Equalizer
}

@Composable
private fun NoMusic(graph: AppGraph, access: LibraryAccess, modifier: Modifier = Modifier) {
    val scan by graph.library.scan.collectAsState()
    if (access.granted && !scan.finishedOnce) return Message("Looking for music…", modifier)
    Message(scan.error?.let { "Reading your music failed: $it" } ?: access.message, modifier, access.actionLabel, access.onAction)
}

// ---------------------------------------------------------------- Songs

@Composable
fun SongsScreen(graph: AppGraph, access: LibraryAccess) {
    var query by rememberSaveable { mutableStateOf("") }
    val sort = graph.preferences.sort
    val all = remember(sort) { TrackList.All(sort) }
    var search by remember { mutableStateOf<TrackList?>(null) }
    LaunchedEffect(query) {
        if (query.isNotBlank()) delay(150) // wait for a pause in typing
        search = if (query.isBlank()) null else TrackList.Search(query)
    }
    Column(Modifier.fillMaxSize()) {
        TextInput(
            query, { query = it }, "Search songs, artists, albums",
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp), MjolnirIcons.Search,
        )
        TrackListView(graph, search ?: all, access, modifier = Modifier.weight(1f)) { count ->
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(songs(count), color = MjolnirPalette.TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                if (search == null) QuietAction(sort.label, MjolnirIcons.Sort) { graph.navigator.sheet = Sheet.SortOrder }
            }
        }
    }
}

/** A list of tracks; tapping one plays the list from there. */
@Composable
private fun TrackListView(
    graph: AppGraph,
    list: TrackList,
    access: LibraryAccess?,
    modifier: Modifier = Modifier,
    empty: String = "Nothing here yet.",
    header: @Composable (count: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pager = remember(list) { TrackPager(graph.library, list, scope) }
    val revision by graph.library.revision.collectAsState()
    LaunchedEffect(pager, revision) { pager.reload() }
    val player by graph.player.state.collectAsState()
    val playingId = player.current?.trackId
    val listState = rememberLazyListState()

    val count = pager.count ?: return
    if (count == 0 && list is TrackList.Search) return Message("No songs match “${list.text}”.", modifier)
    if (count == 0 && access != null) return NoMusic(graph, access, modifier)
    Box(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), listState, PaddingValues(bottom = 16.dp)) {
            item { header(count) }
            if (count == 0) item {
                Text(empty, Modifier.padding(24.dp), MjolnirPalette.TextSecondary, 15.sp)
            }
            items(count) { index ->
                LaunchedEffect(pager, index) { pager.request(index) }
                TrackRow(
                    graph, pager.peek(index), playingId,
                    menu = { Sheet.TrackMenu(it, playlistId = (list as? TrackList.Playlist)?.id) },
                    onClick = { graph.play(list, index) },
                )
            }
        }
        FastScroller(listState, count, Modifier.align(Alignment.CenterEnd))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    graph: AppGraph,
    track: TrackListItem?,
    playingId: Long?,
    menu: (TrackListItem) -> Sheet = { Sheet.TrackMenu(it) },
    onClick: () -> Unit,
) {
    val playing = track != null && track.trackId == playingId
    val compact = graph.preferences.compactRows
    val cover = if (compact) 38.dp else 50.dp
    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = track != null,
                onLongClick = { track?.let { graph.navigator.sheet = menu(it) } },
                onClick = onClick,
            )
            .background(if (playing) MjolnirPalette.MidnightBlueLight else Color.Transparent)
            .padding(start = 16.dp, end = 12.dp, top = if (compact) 4.dp else 7.dp, bottom = if (compact) 4.dp else 7.dp)
            .height(cover),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(graph.art, track?.albumArtUri, Modifier.size(cover).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            TwoLines(
                track?.title.orEmpty(),
                listOfNotNull(track?.artistName, track?.albumTitle).joinToString(" · "),
                if (playing) MjolnirPalette.Highlight else MjolnirPalette.TextPrimary,
            )
        }
        if (track != null) {
            Column(Modifier.padding(start = 10.dp), horizontalAlignment = Alignment.End) {
                Text(formatTime(track.durationMs), color = MjolnirPalette.TextSecondary, fontSize = 12.sp)
                if (track.isLossless && !compact) {
                    Text(track.codec.orEmpty(), color = MjolnirPalette.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            IconAction(MjolnirIcons.More, "More options for ${track.title}", size = 20.dp) { graph.navigator.sheet = menu(track) }
        }
    }
}

@Composable
private fun TwoLines(first: String, second: String, color: Color = MjolnirPalette.TextPrimary) {
    Text(first, color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(second, color = MjolnirPalette.TextSecondary, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

// ---------------------------------------------------------------- Browsing

@Composable
fun AlbumsScreen(graph: AppGraph, access: LibraryAccess) {
    val albums = rememberRows(graph) { graph.library.dao.albums() } ?: return
    if (albums.isEmpty()) return NoMusic(graph, access)
    LazyVerticalGrid(
        GridCells.Adaptive(graph.preferences.gridSize.minWidthDp.dp),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(albums, key = AlbumRow::id) { album ->
            Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable { graph.navigator.open(album.page()) }) {
                Art(graph.art, album.artUri, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)), sizePx = 400)
                Spacer(Modifier.height(7.dp))
                TwoLines(album.title, album.artistName)
            }
        }
    }
}

private fun AlbumRow.page() =
    Page.Tracks(title, listOfNotNull(artistName, year?.toString()).joinToString(" · "), artUri, TrackList.Album(id))

@Composable
fun ArtistsScreen(graph: AppGraph, access: LibraryAccess) {
    val artists = rememberRows(graph) { graph.library.dao.artists() } ?: return
    if (artists.isEmpty()) return NoMusic(graph, access)
    val state = rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state) {
            items(artists, key = ArtistRow::id) { artist ->
                NameRow(artist.name, songs(artist.trackCount), { Initial(artist.name) }) {
                    graph.navigator.open(Page.Tracks(artist.name, "", null, TrackList.Artist(artist.id)))
                }
            }
        }
        FastScroller(state, artists.size, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun Initial(name: String) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(Brush.linearGradient(listOf(MjolnirPalette.HighlightDark, MjolnirPalette.MidnightBlueLight))),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = MjolnirPalette.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GenresScreen(graph: AppGraph, access: LibraryAccess) {
    val genres = rememberRows(graph) { graph.library.dao.genres() } ?: return
    if (genres.isEmpty()) return NoMusic(graph, access)
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(genres, key = GenreRow::id) { genre ->
            Column(
                Modifier.clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(MjolnirPalette.HighlightDark, MjolnirPalette.MidnightBlue)))
                    .clickable { graph.navigator.open(Page.Tracks(genre.name, "", null, TrackList.Genre(genre.id))) }
                    .padding(16.dp).height(70.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(genre.name, color = MjolnirPalette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(songs(genre.trackCount), color = MjolnirPalette.TextPrimary.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun PlaylistsScreen(graph: AppGraph) {
    val playlists = rememberRows(graph) { graph.library.dao.playlists() } ?: return
    val navigator = graph.navigator
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Box(Modifier.padding(start = 16.dp, bottom = 10.dp)) {
                FilledAction("New playlist", MjolnirIcons.Add) {
                    navigator.sheet = Sheet.EnterName("New playlist", "", "Create") { name ->
                        graph.scope.launch { graph.library.createPlaylist(name, emptyList()) }
                    }
                }
            }
        }
        item {
            NameRow("Favorites", "Songs you gave a heart", {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(MjolnirPalette.HighlightDark), Alignment.Center) {
                    Icon(MjolnirIcons.Heart, null, Modifier.size(26.dp), MjolnirPalette.TextPrimary)
                }
            }) { navigator.open(Page.Tracks("Favorites", "", null, TrackList.Favorites)) }
        }
        items(playlists, key = PlaylistRow::id) { playlist ->
            NameRow(playlist.name, songs(playlist.trackCount), {
                Art(graph.art, playlist.artUri, Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)))
            }) { navigator.open(Page.Tracks(playlist.name, "", playlist.artUri, TrackList.Playlist(playlist.id))) }
        }
    }
}

@Composable
private fun NameRow(name: String, detail: String, leading: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) { TwoLines(name, detail) }
    }
}

// ---------------------------------------------------------------- One album, artist, playlist...

@Composable
fun TracksPage(graph: AppGraph, page: Page.Tracks) {
    val tint by produceState(MjolnirPalette.MidnightBlueLight, page.artUri) {
        value = page.artUri?.let { graph.art.color(it) } ?: MjolnirPalette.MidnightBlueLight
    }
    val empty = when (page.list) {
        TrackList.Favorites -> "Tap the heart on a song to keep it here."
        is TrackList.Playlist -> "Add songs with the menu next to them."
        else -> "Nothing here yet."
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.copy(alpha = 0.7f), 0.45f to Color.Transparent))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconAction(MjolnirIcons.Back, "Back", onClick = graph.navigator::back)
            Spacer(Modifier.weight(1f))
            IconAction(MjolnirIcons.More, "More options") { graph.navigator.sheet = Sheet.ListMenu(page) }
        }
        TrackListView(graph, page.list, null, Modifier.weight(1f), empty) { count ->
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (page.artUri != null) {
                        Art(graph.art, page.artUri, Modifier.size(132.dp).clip(RoundedCornerShape(14.dp)), sizePx = 400)
                        Spacer(Modifier.width(16.dp))
                    }
                    Column {
                        Text(page.title, color = MjolnirPalette.TextPrimary, fontSize = 25.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        if (page.subtitle.isNotEmpty()) Text(page.subtitle, color = MjolnirPalette.TextPrimary, fontSize = 14.sp)
                        Text(songs(count), color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
                    }
                }
                if (count > 0) {
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledAction("Play", MjolnirIcons.Play) { graph.play(page.list, 0) }
                        QuietAction("Shuffle", MjolnirIcons.Shuffle) {
                            if (!graph.player.shuffle.value) graph.player.toggleShuffle()
                            graph.play(page.list, (0 until count).random())
                        }
                    }
                }
            }
        }
    }
}

/** Reloads whenever the library changes; null until first loaded. */
@Composable
private fun <T> rememberRows(graph: AppGraph, load: suspend () -> List<T>): List<T>? {
    val revision by graph.library.revision.collectAsState()
    val rows by produceState<List<T>?>(null, revision) { value = load() }
    return rows
}

private fun songs(count: Int) = if (count == 1) "1 song" else "$count songs"

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val seconds = (total % 60).toString().padStart(2, '0')
    val minutes = total / 60 % 60
    return if (total >= 3600) "${total / 3600}:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}
