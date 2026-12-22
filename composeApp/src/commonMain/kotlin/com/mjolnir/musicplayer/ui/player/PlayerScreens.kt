package com.mjolnir.musicplayer.ui.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.player.PlayerEngine
import com.mjolnir.musicplayer.player.PlayerState
import com.mjolnir.musicplayer.player.RepeatMode
import com.mjolnir.musicplayer.ui.Sheet
import com.mjolnir.musicplayer.ui.components.Art
import com.mjolnir.musicplayer.ui.components.ArtLoader
import com.mjolnir.musicplayer.ui.components.IconAction
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.Spectrum
import com.mjolnir.musicplayer.ui.library.TrackRow
import com.mjolnir.musicplayer.ui.library.formatTime
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

/** The cover's colour, or midnight blue; changes softly from track to track. */
@Composable
private fun coverColor(graph: AppGraph, uri: String?): Color {
    val wanted by produceState(MjolnirPalette.MidnightBlueLight, uri, graph.preferences.coverColors) {
        val color = if (graph.preferences.coverColors) uri?.let { graph.art.color(it) } else null
        value = color ?: MjolnirPalette.MidnightBlueLight
    }
    val color by animateColorAsState(wanted, tween(600))
    return color
}

/** The bar above the tabs; tap it or swipe up to open [NowPlayingScreen]. */
@Composable
fun MiniPlayer(graph: AppGraph) {
    val state by graph.player.state.collectAsState()
    val track = state.current ?: return
    val color = coverColor(graph, track.albumArtUri)
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).clip(RoundedCornerShape(16.dp))
            .background(MjolnirPalette.MidnightBlueLight)
            .background(Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.35f))))
            .pointerInput(Unit) {
                var moved = 0f
                detectVerticalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = { if (moved < -30.dp.toPx()) graph.navigator.playerOpen = true },
                ) { change, amount -> change.consume(); moved += amount }
            }
            .clickable { graph.navigator.playerOpen = true }
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 9.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(graph.art, track.albumArtUri, Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, color = MjolnirPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.error ?: track.artistName.orEmpty(), color = MjolnirPalette.TextPrimary.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PlayPause(graph.player, state.isPlaying, 44.dp)
            IconAction(MjolnirIcons.Next, "Next", onClick = graph.player::next)
        }
        ProgressLine(graph.player, state.durationMs)
    }
}

@Composable
private fun ProgressLine(player: PlayerEngine, durationMs: Long) {
    val position by player.positionMs.collectAsState()
    val fraction = if (durationMs > 0) (position.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(3.dp).background(Color.Black.copy(alpha = 0.3f))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(MjolnirPalette.Highlight))
    }
}

/** The full player. As a side panel on wide windows it has no close button. */
@Composable
fun NowPlayingScreen(graph: AppGraph, modifier: Modifier = Modifier, panel: Boolean = false, insets: Modifier = Modifier) {
    val state by graph.player.state.collectAsState()
    val track = state.current ?: return
    var showQueue by remember { mutableStateOf(false) }
    val color = coverColor(graph, track.albumArtUri)

    Column(
        modifier.fillMaxSize().background(MjolnirPalette.JetBlack)
            .background(Brush.verticalGradient(0f to color, 0.75f to Color.Transparent))
            // Inside the background, so the colour reaches behind the status bar.
            .then(insets)
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!panel) IconAction(MjolnirIcons.Down, "Close player", size = 30.dp, onClick = graph.navigator::back)
            else Spacer(Modifier.width(48.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (showQueue) "Queue" else "Now playing", color = MjolnirPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text("${state.index + 1} of ${state.queue.size}", color = MjolnirPalette.TextPrimary.copy(alpha = 0.7f), fontSize = 12.sp)
            }
            IconAction(MjolnirIcons.More, "Song options") { graph.navigator.sheet = Sheet.TrackMenu(track) }
        }
        Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            Crossfade(showQueue) { queue ->
                if (queue) Queue(graph, state) else Cover(graph, state)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            if (graph.preferences.spectrum && !showQueue) {
                Spectrum(graph.spectrum, state.isPlaying, Modifier.fillMaxWidth().height(44.dp))
                Spacer(Modifier.height(12.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(track.title, color = MjolnirPalette.TextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state.error ?: listOfNotNull(track.artistName, track.albumTitle).joinToString(" · "),
                        color = if (state.error != null) MjolnirPalette.Highlight else MjolnirPalette.TextPrimary.copy(alpha = 0.75f),
                        fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                val favorites by graph.library.favorites.collectAsState()
                val favorite = track.trackId in favorites
                IconAction(
                    if (favorite) MjolnirIcons.Heart else MjolnirIcons.HeartOutline,
                    if (favorite) "Remove from favorites" else "Add to favorites", size = 28.dp, active = favorite,
                ) { graph.library.toggleFavorite(track.trackId) }
            }
            SeekBar(graph.player, state.durationMs)
            Transport(graph, state)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) {
                val sleepAt by graph.player.sleepAt.collectAsState()
                IconAction(MjolnirIcons.Sleep, if (sleepAt != null) "Sleep timer is on" else "Sleep timer", active = sleepAt != null) {
                    graph.navigator.sheet = Sheet.SleepTimer
                }
                IconAction(MjolnirIcons.Playlist, if (showQueue) "Show cover" else "Show queue", active = showQueue) { showQueue = !showQueue }
            }
        }
    }
}

/** Swipe sideways to change track, down to close the player. */
@Composable
private fun Cover(graph: AppGraph, state: PlayerState) {
    // Slightly smaller while paused, so the state is clear at a glance.
    val scale by animateFloatAsState(if (state.isPlaying) 1f else 0.9f)
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                var moved = 0f
                detectHorizontalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = {
                        if (moved < -60.dp.toPx()) graph.player.next()
                        if (moved > 60.dp.toPx()) graph.player.previous()
                    },
                ) { change, amount -> change.consume(); moved += amount }
            }
            .pointerInput(Unit) {
                var moved = 0f
                detectVerticalDragGestures(
                    onDragStart = { moved = 0f },
                    onDragEnd = { if (moved > 80.dp.toPx()) graph.navigator.playerOpen = false },
                ) { change, amount -> change.consume(); moved += amount }
            }
            .padding(horizontal = 28.dp, vertical = 16.dp),
        Alignment.Center,
    ) {
        Crossfade(state.current?.albumArtUri, Modifier.aspectRatio(1f).scale(scale).clip(RoundedCornerShape(22.dp))) { uri ->
            Art(graph.art, uri, Modifier.fillMaxSize(), ArtLoader.LARGE)
        }
    }
}

@Composable
private fun Queue(graph: AppGraph, state: PlayerState) {
    val listState = rememberLazyListState(state.index.coerceAtLeast(0))
    LazyColumn(Modifier.fillMaxSize(), listState) {
        itemsIndexed(state.queue) { index, item ->
            TrackRow(
                graph, item, if (index == state.index) item.trackId else null,
                menu = { Sheet.TrackMenu(it, queueIndex = index) },
                onClick = { graph.player.playAt(index) },
            )
        }
    }
}

@Composable
private fun Transport(graph: AppGraph, state: PlayerState) {
    val shuffle by graph.player.shuffle.collectAsState()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        IconAction(MjolnirIcons.Shuffle, if (shuffle) "Shuffle on" else "Shuffle off", active = shuffle, onClick = graph.player::toggleShuffle)
        IconAction(MjolnirIcons.Previous, "Previous", size = 38.dp, onClick = graph.player::previous)
        PlayPause(graph.player, state.isPlaying, 72.dp)
        IconAction(MjolnirIcons.Next, "Next", size = 38.dp, onClick = graph.player::next)
        Box(contentAlignment = Alignment.Center) {
            IconAction(MjolnirIcons.Repeat, "Repeat ${state.repeat.name.lowercase()}", active = state.repeat != RepeatMode.OFF) {
                graph.player.setRepeat(RepeatMode.entries[(state.repeat.ordinal + 1) % RepeatMode.entries.size])
            }
            if (state.repeat == RepeatMode.ONE) Text("1", color = MjolnirPalette.Highlight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SeekBar(player: PlayerEngine, durationMs: Long) {
    val position by player.positionMs.collectAsState()
    var dragging by remember { mutableStateOf<Float?>(null) }
    val end = durationMs.coerceAtLeast(1).toFloat()
    val shown = (dragging ?: position.toFloat()).coerceIn(0f, end)
    Slider(
        value = shown,
        onValueChange = { dragging = it },
        onValueChangeFinished = {
            dragging?.let { player.seekTo(it.toLong()) }
            dragging = null
        },
        valueRange = 0f..end,
        colors = SliderDefaults.colors(
            thumbColor = MjolnirPalette.Highlight, activeTrackColor = MjolnirPalette.Highlight,
            inactiveTrackColor = MjolnirPalette.TextPrimary.copy(alpha = 0.2f),
        ),
    )
    Row(Modifier.fillMaxWidth()) {
        Text(formatTime(shown.toLong()), color = MjolnirPalette.TextPrimary.copy(alpha = 0.7f), fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(formatTime(durationMs), color = MjolnirPalette.TextPrimary.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}

@Composable
private fun PlayPause(player: PlayerEngine, isPlaying: Boolean, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MjolnirPalette.Highlight).clickable(onClick = player::togglePlayPause),
        Alignment.Center,
    ) {
        Icon(
            if (isPlaying) MjolnirIcons.Pause else MjolnirIcons.Play,
            if (isPlaying) "Pause" else "Play",
            Modifier.size(size * 0.55f), MjolnirPalette.JetBlack,
        )
    }
}
