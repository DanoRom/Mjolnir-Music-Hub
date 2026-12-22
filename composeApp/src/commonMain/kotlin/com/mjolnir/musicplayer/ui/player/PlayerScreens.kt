package com.mjolnir.musicplayer.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.player.PlayerEngine
import com.mjolnir.musicplayer.player.RepeatMode
import com.mjolnir.musicplayer.ui.components.Art
import com.mjolnir.musicplayer.ui.components.ArtLoader
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.library.TrackRow
import com.mjolnir.musicplayer.ui.library.formatTime
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette

/** The bar above the tabs; tapping it opens [NowPlayingScreen]. */
@Composable
fun MiniPlayer(graph: AppGraph) {
    val state by graph.player.state.collectAsState()
    val track = state.current ?: return
    Column(Modifier.fillMaxWidth().background(MjolnirPalette.MidnightBlue)) {
        ProgressLine(graph.player, state.durationMs)
        Row(
            Modifier.fillMaxWidth().clickable { graph.navigator.playerOpen = true }.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Art(graph.art, track.albumArtUri, Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, color = MjolnirPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.error ?: track.artistName.orEmpty(), color = MjolnirPalette.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PlayPause(graph.player, state.isPlaying, 44.dp)
            Control(MjolnirIcons.Next, "Next", onClick = graph.player::next)
        }
    }
}

@Composable
private fun ProgressLine(player: PlayerEngine, durationMs: Long) {
    val position by player.positionMs.collectAsState()
    val fraction = if (durationMs > 0) (position.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(2.dp).background(MjolnirPalette.BurgundyRed)) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(MjolnirPalette.FerrariRed))
    }
}

@Composable
fun NowPlayingScreen(graph: AppGraph) {
    val state by graph.player.state.collectAsState()
    val track = state.current ?: return
    var showQueue by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().background(MjolnirPalette.JetBlack).padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = graph.navigator::back) {
                Icon(MjolnirIcons.Down, "Close player", tint = MjolnirPalette.TextPrimary)
            }
            Spacer(Modifier.weight(1f))
            Text("${state.index + 1} / ${state.queue.size}", color = MjolnirPalette.TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showQueue = !showQueue }) {
                Text(if (showQueue) "Cover" else "Queue", color = MjolnirPalette.FerrariRed)
            }
        }
        if (showQueue) {
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.index.coerceAtLeast(0))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState) {
                itemsIndexed(state.queue) { index, item ->
                    TrackRow(graph, item, track.trackId, onClick = { graph.player.playAt(index) })
                }
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Art(graph.art, track.albumArtUri, Modifier.aspectRatio(1f).clip(RoundedCornerShape(16.dp)), sizePx = ArtLoader.LARGE)
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(8.dp))
            Text(track.title, color = MjolnirPalette.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(track.artistName, track.albumTitle).joinToString(" · "),
                color = MjolnirPalette.TextSecondary, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            state.error?.let { Text(it, color = MjolnirPalette.FerrariRed, fontSize = 13.sp) }
            SeekBar(graph.player, state.durationMs)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Control(
                    MjolnirIcons.Shuffle, if (state.shuffle) "Shuffle on" else "Shuffle off",
                    active = state.shuffle, onClick = { graph.player.setShuffle(!state.shuffle) },
                )
                Control(MjolnirIcons.Previous, "Previous", size = 36.dp, onClick = graph.player::previous)
                PlayPause(graph.player, state.isPlaying, 68.dp)
                Control(MjolnirIcons.Next, "Next", size = 36.dp, onClick = graph.player::next)
                Box(contentAlignment = Alignment.Center) {
                    Control(
                        MjolnirIcons.Repeat, "Repeat ${state.repeat.name.lowercase()}",
                        active = state.repeat != RepeatMode.OFF,
                        onClick = {
                            graph.player.setRepeat(
                                when (state.repeat) {
                                    RepeatMode.OFF -> RepeatMode.ALL
                                    RepeatMode.ALL -> RepeatMode.ONE
                                    RepeatMode.ONE -> RepeatMode.OFF
                                }
                            )
                        },
                    )
                    if (state.repeat == RepeatMode.ONE) {
                        Text("1", color = MjolnirPalette.FerrariRed, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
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
            thumbColor = MjolnirPalette.FerrariRed,
            activeTrackColor = MjolnirPalette.FerrariRed,
            inactiveTrackColor = MjolnirPalette.BurgundyRed,
        ),
    )
    Row(Modifier.fillMaxWidth()) {
        Text(formatTime(shown.toLong()), color = MjolnirPalette.TextSecondary, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Text(formatTime(durationMs), color = MjolnirPalette.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun PlayPause(player: PlayerEngine, isPlaying: Boolean, size: Dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(MjolnirPalette.FerrariRed).clickable(onClick = player::togglePlayPause),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isPlaying) MjolnirIcons.Pause else MjolnirIcons.Play,
            if (isPlaying) "Pause" else "Play",
            tint = MjolnirPalette.JetBlack, modifier = Modifier.size(size * 0.55f),
        )
    }
}

@Composable
private fun Control(icon: ImageVector, label: String, size: Dp = 26.dp, active: Boolean = false, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, label, tint = if (active) MjolnirPalette.FerrariRed else MjolnirPalette.TextPrimary, modifier = Modifier.size(size))
    }
}
