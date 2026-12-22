package com.mjolnir.musicplayer

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.mjolnir.musicplayer.ui.App
import com.mjolnir.musicplayer.ui.components.ArtLoader
import com.mjolnir.musicplayer.ui.library.LibraryAccess
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.swing.JFileChooser

private const val FOLDER = "musicFolder"

fun main() {
    val settings = DesktopSettings()
    fun musicFolder() = File(settings.get(FOLDER) ?: File(System.getProperty("user.home"), "Music").path)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val equalizer = BiquadEqualizer()
    val art = DesktopArt()
    val db = buildMjolnirDatabase(getDatabaseBuilder(dataDir))
    val graph = AppGraph(
        library = Library(
            db, DesktopMediaSource { listOf(musicFolder()) },
            ArtWorker(db.libraryDao(), art, MusicBrainzClient(HttpClient(CIO))),
            scope,
        ),
        player = DesktopPlayer(equalizer),
        art = ArtLoader { uri, _ -> art.decode(uri) },
        equalizer = equalizer,
        settings = settings,
        mainScope = scope,
    )

    application {
        Window(
            onCloseRequest = ::exitApplication,
            title = "Mjolnir",
            state = rememberWindowState(size = DpSize(480.dp, 880.dp)),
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
