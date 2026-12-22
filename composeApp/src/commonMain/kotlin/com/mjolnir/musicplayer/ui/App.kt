package com.mjolnir.musicplayer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjolnir.musicplayer.AppGraph
import com.mjolnir.musicplayer.ui.components.IconAction
import com.mjolnir.musicplayer.ui.components.MjolnirIcons
import com.mjolnir.musicplayer.ui.components.MjolnirMark
import com.mjolnir.musicplayer.ui.equalizer.EqualizerScreen
import com.mjolnir.musicplayer.ui.library.AlbumsScreen
import com.mjolnir.musicplayer.ui.library.ArtistsScreen
import com.mjolnir.musicplayer.ui.library.GenresScreen
import com.mjolnir.musicplayer.ui.library.HomeScreen
import com.mjolnir.musicplayer.ui.library.LibraryAccess
import com.mjolnir.musicplayer.ui.library.PlaylistsScreen
import com.mjolnir.musicplayer.ui.library.SongsScreen
import com.mjolnir.musicplayer.ui.library.TracksPage
import com.mjolnir.musicplayer.ui.library.icon
import com.mjolnir.musicplayer.ui.player.MiniPlayer
import com.mjolnir.musicplayer.ui.player.NowPlayingScreen
import com.mjolnir.musicplayer.ui.theme.MjolnirPalette
import com.mjolnir.musicplayer.ui.theme.MjolnirTheme

/** The whole app. [modifier] applies the platform's system-bar padding. */
@Composable
fun App(graph: AppGraph, access: LibraryAccess, modifier: Modifier = Modifier) {
    MjolnirTheme {
        BoxWithConstraints(Modifier.fillMaxSize().background(MjolnirPalette.JetBlack)) {
            val state by graph.player.state.collectAsState()
            val navigator = graph.navigator
            val focus = LocalFocusManager.current
            val keyboard = LocalSoftwareKeyboardController.current
            // Puts the keyboard away when the user moves on.
            LaunchedEffect(navigator.sheet, navigator.tab, navigator.page, navigator.playerOpen) {
                if (navigator.sheet !is Sheet.EnterName) {
                    focus.clearFocus(force = true)
                    keyboard?.hide()
                }
            }
            if (maxWidth >= 860.dp) {
                Row(Modifier.fillMaxSize().then(modifier)) {
                    SideBar(graph)
                    Box(Modifier.weight(1f)) { Content(graph, access, wide = true) }
                    if (state.current != null) NowPlayingScreen(graph, Modifier.width(360.dp), panel = true)
                }
            } else {
                Column(Modifier.fillMaxSize().then(modifier)) {
                    Box(Modifier.weight(1f)) { Content(graph, access, wide = false) }
                    MiniPlayer(graph)
                    TabBar(graph)
                }
                AnimatedVisibility(
                    graph.navigator.playerOpen && state.current != null,
                    enter = slideInVertically { it }, exit = slideOutVertically { it },
                ) { NowPlayingScreen(graph, insets = modifier) }
            }
            Box(modifier) { SheetHost(graph) }
        }
    }
}

@Composable
private fun Content(graph: AppGraph, access: LibraryAccess, wide: Boolean) {
    val navigator = graph.navigator
    // Keeps scroll positions while other screens are shown.
    val holder = rememberSaveableStateHolder()
    AnimatedContent(navigator.page to navigator.tab, transitionSpec = { fadeIn() togetherWith fadeOut() }) { (page, tab) ->
        holder.SaveableStateProvider(page?.toString() ?: tab.name) {
            when (page) {
                is Page.Tracks -> TracksPage(graph, page)
                Page.Settings -> SettingsScreen(graph)
                null -> Column(Modifier.fillMaxSize()) {
                    TopBar(graph, access, tab, brand = tab == Tab.HOME && !wide)
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            Tab.HOME -> HomeScreen(graph, access)
                            Tab.SONGS -> SongsScreen(graph, access)
                            Tab.ALBUMS -> AlbumsScreen(graph, access)
                            Tab.ARTISTS -> ArtistsScreen(graph, access)
                            Tab.GENRES -> GenresScreen(graph, access)
                            Tab.PLAYLISTS -> PlaylistsScreen(graph)
                            Tab.EQ -> EqualizerScreen(graph)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBar(graph: AppGraph, access: LibraryAccess, tab: Tab, brand: Boolean) {
    val scan by graph.library.scan.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (brand) {
            MjolnirMark(Modifier.size(34.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(if (brand) "Mjolnir" else tab.label, color = MjolnirPalette.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            if (scan.running && scan.saved > 0) {
                Text("Adding music… ${scan.saved}", color = MjolnirPalette.TextSecondary, fontSize = 12.sp)
            }
        }
        if (access.granted && !scan.running && tab != Tab.EQ && tab != Tab.PLAYLISTS) {
            IconAction(MjolnirIcons.Refresh, "Rescan music", onClick = graph.library::refresh)
        }
        IconAction(MjolnirIcons.Settings, "Settings") { graph.navigator.open(Page.Settings) }
    }
}

@Composable
private fun TabBar(graph: AppGraph) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        graph.preferences.tabs.forEach { tab ->
            val color = if (tab == graph.navigator.tab) MjolnirPalette.Highlight else MjolnirPalette.TextSecondary
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { graph.navigator.select(tab) }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(tab.icon(), null, Modifier.size(24.dp), color)
                Spacer(Modifier.height(2.dp))
                Text(tab.label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun SideBar(graph: AppGraph) {
    Column(
        Modifier.width(210.dp).fillMaxHeight().background(MjolnirPalette.MidnightBlue).padding(12.dp),
        Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.padding(start = 8.dp, top = 8.dp, bottom = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            MjolnirMark(Modifier.size(38.dp))
            Spacer(Modifier.width(12.dp))
            Text("Mjolnir", color = MjolnirPalette.TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        graph.preferences.tabs.forEach { tab ->
            val selected = tab == graph.navigator.tab
            val color = if (selected) MjolnirPalette.Highlight else MjolnirPalette.TextPrimary
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (selected) MjolnirPalette.MidnightBlueLight else MjolnirPalette.MidnightBlue)
                    .clickable { graph.navigator.select(tab) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(tab.icon(), null, Modifier.size(22.dp), color)
                Spacer(Modifier.width(14.dp))
                Text(tab.label, color = color, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
