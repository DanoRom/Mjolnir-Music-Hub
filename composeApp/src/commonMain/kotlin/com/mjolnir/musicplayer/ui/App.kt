package com.mjolnir.musicplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.MjolnirMark
import com.mjolnir.musicplayer.ui.equalizer.EqualizerScreen
import com.mjolnir.musicplayer.ui.library.AlbumsScreen
import com.mjolnir.musicplayer.ui.library.ArtistsScreen
import com.mjolnir.musicplayer.ui.library.DetailScreen
import com.mjolnir.musicplayer.ui.library.GenresScreen
import com.mjolnir.musicplayer.ui.library.LibraryAccess
import com.mjolnir.musicplayer.ui.library.SongsScreen
import com.mjolnir.musicplayer.ui.player.MiniPlayer
import com.mjolnir.musicplayer.ui.player.NowPlayingScreen
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import com.mjolnir.musicplayer.ui.theme.MjolnirTheme

/** The whole app. [modifier] applies the platform's system-bar padding. */
@Composable
fun App(graph: AppGraph, access: LibraryAccess, modifier: Modifier = Modifier) {
    MjolnirTheme {
        Box(Modifier.fillMaxSize().background(MjolnirPalette.JetBlack).then(modifier)) {
            val navigator = graph.navigator
            val player by graph.player.state.collectAsState()
            if (navigator.playerOpen && player.current != null) {
                NowPlayingScreen(graph)
            } else {
                Column(Modifier.fillMaxSize()) {
                    val detail = navigator.detail
                    if (detail == null && navigator.tab != Tab.EQ) TopBar(graph, access)
                    Box(Modifier.weight(1f)) {
                        when {
                            detail != null -> DetailScreen(graph, detail)
                            navigator.tab == Tab.SONGS -> SongsScreen(graph, access)
                            navigator.tab == Tab.ALBUMS -> AlbumsScreen(graph)
                            navigator.tab == Tab.ARTISTS -> ArtistsScreen(graph)
                            navigator.tab == Tab.GENRES -> GenresScreen(graph)
                            else -> EqualizerScreen(graph.eq)
                        }
                    }
                    MiniPlayer(graph)
                    TabBar(navigator)
                }
            }
        }
    }
}

@Composable
private fun TopBar(graph: AppGraph, access: LibraryAccess) {
    val scan by graph.library.scan.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MjolnirMark(Modifier.size(32.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("MJOLNIR", color = MjolnirPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            if (scan.running && scan.saved > 0) {
                Text("Adding music… ${scan.saved}", color = MjolnirPalette.TextSecondary, fontSize = 12.sp)
            }
        }
        if (access.granted) {
            IconButton(onClick = graph.library::refresh, enabled = !scan.running) {
                Icon(
                    MjolnirIcons.Refresh, "Rescan music",
                    tint = if (scan.running) MjolnirPalette.BurgundyRed else MjolnirPalette.TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun TabBar(navigator: Navigator) {
    Row(Modifier.fillMaxWidth().background(MjolnirPalette.MidnightBlue)) {
        Tab.entries.forEach { tab ->
            val color = if (tab == navigator.tab) MjolnirPalette.FerrariRed else MjolnirPalette.TextSecondary
            Column(
                Modifier.weight(1f).clickable { navigator.select(tab) }.padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    when (tab) {
                        Tab.SONGS -> MjolnirIcons.Song
                        Tab.ALBUMS -> MjolnirIcons.Album
                        Tab.ARTISTS -> MjolnirIcons.Artist
                        Tab.GENRES -> MjolnirIcons.Genre
                        Tab.EQ -> MjolnirIcons.Equalizer
                    },
                    contentDescription = null, tint = color, modifier = Modifier.size(24.dp),
                )
                Text(tab.label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
