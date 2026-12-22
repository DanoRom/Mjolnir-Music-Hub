package com.mjolnir.musicplayer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.data.db.relation.AlbumRow
import com.mjolnir.musicplayer.data.db.relation.ArtistRow
import com.mjolnir.musicplayer.data.db.relation.GenreRow
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.library.TrackList
import com.mjolnir.musicplayer.ui.Detail
import com.mjolnir.musicplayer.ui.components.Art
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.MjolnirMark
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import kotlinx.coroutines.delay

/** How the app gets at music on this platform, and what to offer the user. */
class LibraryAccess(
    val granted: Boolean,
    /** Shown when access is missing or no music was found. */
    val message: String,
    val actionLabel: String,
    val onAction: () -> Unit,
)

@Composable
fun SongsScreen(graph: AppGraph, access: LibraryAccess) {
    var query by rememberSaveable { mutableStateOf("") }
    var list by remember { mutableStateOf<TrackList>(TrackList.All) }
    LaunchedEffect(query) {
        if (query.isNotBlank()) delay(150) // wait for a pause in typing
        list = if (query.isBlank()) TrackList.All else TrackList.Search(query)
    }
    Column(Modifier.fillMaxSize()) {
        SearchField(query, onChange = { query = it })
        TrackListView(graph, list, access, modifier = Modifier.weight(1f)) { count ->
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(songs(count), color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                if (list == TrackList.All) {
                    RedButton("Shuffle all", onClick = graph::shuffleAll)
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MjolnirPalette.MidnightBlue)
            .border(1.dp, MjolnirPalette.BurgundyRed, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MjolnirIcons.Search, null, tint = MjolnirPalette.TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text("Search songs, artists, albums", color = MjolnirPalette.TextSecondary, fontSize = 15.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = MjolnirPalette.TextPrimary, fontSize = 15.sp),
                cursorBrush = SolidColor(MjolnirPalette.FerrariRed),
                modifier = Modifier.fillMaxWidth(),
            )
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
    header: @Composable (count: Int) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pager = remember(list) { TrackPager(graph.library, list, scope) }
    val revision by graph.library.revision.collectAsState()
    LaunchedEffect(pager, revision) { pager.reload() }

    val player by graph.player.state.collectAsState()
    val scan by graph.library.scan.collectAsState()
    val playingId = player.current?.trackId
    val count = pager.count

    if (count == null) return
    if (count == 0 && list is TrackList.Search) {
        Message("No songs match “${list.text}”.", modifier)
        return
    }
    if (count == 0 && access != null) {
        when {
            !access.granted || scan.finishedOnce -> Message(
                scan.error?.let { "Reading your music failed: $it" } ?: access.message,
                modifier, access.actionLabel, access.onAction,
            )
            else -> Message("Looking for music…", modifier)
        }
        return
    }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { header(count) }
        items(count) { index ->
            LaunchedEffect(pager, index) { pager.request(index) }
            TrackRow(graph, pager.peek(index), playingId, onClick = { graph.play(list, index) })
        }
    }
}

@Composable
fun TrackRow(graph: AppGraph, track: TrackListItem?, playingId: Long?, onClick: () -> Unit) {
    val playing = track != null && track.trackId == playingId
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = track != null, onClick = onClick)
            .background(if (playing) MjolnirPalette.MidnightBlueLight else MjolnirPalette.JetBlack)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(graph.art, track?.albumArtUri, Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track?.title.orEmpty(),
                color = if (playing) MjolnirPalette.FerrariRed else MjolnirPalette.TextPrimary,
                fontSize = 15.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(track?.artistName, track?.albumTitle).joinToString(" · "),
                color = MjolnirPalette.TextSecondary, fontSize = 13.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (track != null) {
            Spacer(Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(formatTime(track.durationMs), color = MjolnirPalette.TextSecondary, fontSize = 12.sp)
                if (track.isLossless) {
                    Text(track.codec.orEmpty(), color = MjolnirPalette.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AlbumsScreen(graph: AppGraph) {
    val albums = rememberRows(graph) { graph.library.dao.albums() } ?: return
    if (albums.isEmpty()) return Message("No albums yet.")
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        items(albums, key = AlbumRow::id) { album ->
            Column(
                Modifier.clickable {
                    graph.navigator.open(
                        Detail(
                            album.title,
                            listOfNotNull(album.artistName, album.year?.toString()).joinToString(" · "),
                            album.artUri, TrackList.Album(album.id),
                        )
                    )
                }
            ) {
                Art(graph.art, album.artUri, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)), sizePx = 400)
                Spacer(Modifier.height(6.dp))
                Text(album.title, color = MjolnirPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(album.artistName, color = MjolnirPalette.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun ArtistsScreen(graph: AppGraph) {
    val artists = rememberRows(graph) { graph.library.dao.artists() } ?: return
    if (artists.isEmpty()) return Message("No artists yet.")
    LazyColumn(Modifier.fillMaxSize()) {
        items(artists, key = ArtistRow::id) { artist ->
            NameRow(artist.name, artist.trackCount) {
                graph.navigator.open(Detail(artist.name, "", null, TrackList.Artist(artist.id)))
            }
        }
    }
}

@Composable
fun GenresScreen(graph: AppGraph) {
    val genres = rememberRows(graph) { graph.library.dao.genres() } ?: return
    if (genres.isEmpty()) return Message("No genres yet.")
    LazyColumn(Modifier.fillMaxSize()) {
        items(genres, key = GenreRow::id) { genre ->
            NameRow(genre.name, genre.trackCount) {
                graph.navigator.open(Detail(genre.name, "", null, TrackList.Genre(genre.id)))
            }
        }
    }
}

@Composable
fun DetailScreen(graph: AppGraph, detail: Detail) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = graph.navigator::back) {
                Icon(MjolnirIcons.Back, "Back", tint = MjolnirPalette.TextPrimary)
            }
            Text(
                detail.title, color = MjolnirPalette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 16.dp),
            )
        }
        TrackListView(graph, detail.list, access = null, modifier = Modifier.weight(1f)) { count ->
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (detail.list is TrackList.Album) {
                    Art(graph.art, detail.artUri, Modifier.size(110.dp).clip(RoundedCornerShape(10.dp)), sizePx = 400)
                    Spacer(Modifier.width(16.dp))
                }
                Column {
                    if (detail.subtitle.isNotEmpty()) {
                        Text(detail.subtitle, color = MjolnirPalette.TextPrimary, fontSize = 14.sp)
                    }
                    Text(songs(count), color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    RedButton("Play") { graph.play(detail.list, 0) }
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

@Composable
private fun NameRow(name: String, count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(name, color = MjolnirPalette.TextPrimary, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(count.toString(), color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
    }
}

@Composable
private fun Message(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MjolnirMark(Modifier.size(84.dp))
        Spacer(Modifier.height(16.dp))
        Text(text, color = MjolnirPalette.TextPrimary, fontSize = 15.sp, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(18.dp))
            RedButton(action, onAction)
        }
    }
}

@Composable
private fun RedButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MjolnirPalette.FerrariRed,
            contentColor = MjolnirPalette.JetBlack,
        ),
    ) { Text(label, fontWeight = FontWeight.Bold) }
}

private fun songs(count: Int) = if (count == 1) "1 song" else "$count songs"

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val seconds = (total % 60).toString().padStart(2, '0')
    val minutes = total / 60 % 60
    return if (total >= 3600) "${total / 3600}:${minutes.toString().padStart(2, '0')}:$seconds" else "$minutes:$seconds"
}
