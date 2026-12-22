package com.mjolnir.musicplayer

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.MenuBar
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.data.albumart.ArtWorker
import com.mjolnir.musicplayer.data.albumart.MusicBrainzClient
import com.mjolnir.musicplayer.data.db.buildMjolnirDatabase
import com.mjolnir.musicplayer.data.db.getDatabaseBuilder
import com.mjolnir.musicplayer.data.metadata.DesktopMediaSource
import com.mjolnir.musicplayer.library.Library
import com.mjolnir.musicplayer.platform.DesktopArt
import com.mjolnir.musicplayer.platform.DesktopSettings
import com.mjolnir.musicplayer.platform.dataDir
import com.mjolnir.musicplayer.player.DesktopPlayer
import com.mjolnir.musicplayer.player.PlayCounter
import com.mjolnir.musicplayer.player.SavedQueue
import com.mjolnir.musicplayer.ui.App
import com.mjolnir.musicplayer.ui.components.ArtLoader
import com.mjolnir.musicplayer.ui.library.LibraryAccess
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import javax.swing.JFileChooser

private const val FOLDER = "musicFolder"

fun main() {
    val settings = DesktopSettings()
    fun musicFolder() = File(settings.get(FOLDER) ?: File(System.getProperty("user.home"), "Music").path)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val preferences = Preferences(settings)
    val equalizer = BiquadEqualizer()
    val art = DesktopArt()
    val db = buildMjolnirDatabase(getDatabaseBuilder(dataDir))
    val graph = AppGraph(
        library = Library(
            db, DesktopMediaSource { listOf(musicFolder()) },
            ArtWorker(db.libraryDao(), art, MusicBrainzClient(HttpClient(CIO))),
            scope,
            fetchCovers = { preferences.onlineCovers },
        ),
        engine = DesktopPlayer(equalizer),
        db = db,
        art = ArtLoader { uri, _ -> art.decode(uri) },
        equalizer = equalizer,
        settings = settings,
        preferences = preferences,
        scope = scope,
    )
    graph.player.restoreSession(graph.library)
    scope.launch { followPlayback(graph, settings) }

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Mjolnir",
            onKeyEvent = { shortcut(graph, it) },
            state = rememberWindowState(size = DpSize(1180.dp, 780.dp)),
        ) {
            LaunchedEffect(Unit) { graph.library.refresh() }
            val chooseFolder = remember {
                {
                    val chooser = JFileChooser(musicFolder()).apply {
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        dialogTitle = "Choose your music folder"
                    }
                    if (chooser.showOpenDialog(window) == JFileChooser.APPROVE_OPTION) {
                        settings.put(FOLDER, chooser.selectedFile.absolutePath)
                        graph.library.refresh()
                    }
                }
            }
            MenuBar {
                Menu("File") { Item("Choose music folder…", onClick = chooseFolder) }
            }
            App(
                graph,
                LibraryAccess(
                    granted = true,
                    message = "No MP3, FLAC, Ogg or WAV files found in your music folder.",
                    actionLabel = "Choose folder",
                    onAction = chooseFolder,
                ),
            )
        }
    }
}

/** Counts plays and remembers the queue for the next start. */
private suspend fun followPlayback(graph: AppGraph, settings: DesktopSettings) {
    val counter = PlayCounter { id -> graph.scope.launch { graph.library.recordPlay(id) } }
    var saved: Any? = null
    while (true) {
        delay(1000)
        val state = graph.player.state.value
        val track = state.current ?: continue
        val position = graph.player.positionMs.value
        if (state.isPlaying) counter.tick(track.trackId, position, state.durationMs)
        if (saved !== state.queue) {
            SavedQueue(state.queue.map { it.trackId }, state.index, position).write(settings)
            saved = state.queue
        } else if (state.isPlaying) {
            SavedQueue.writePosition(settings, state.index, position)
        }
    }
}

/** Space plays or pauses, Ctrl with an arrow skips, Escape goes back. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
private fun shortcut(graph: AppGraph, event: KeyEvent): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    when {
        event.key == Key.Spacebar -> graph.player.togglePlayPause()
        event.key == Key.DirectionRight && event.isCtrlPressed -> graph.player.next()
        event.key == Key.DirectionLeft && event.isCtrlPressed -> graph.player.previous()
        event.key == Key.Escape && graph.navigator.canGoBack -> graph.navigator.back()
        else -> return false
    }
    return true
}
