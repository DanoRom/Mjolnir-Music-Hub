package com.mjolnir.musicplayer

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.data.db.buildMjolnirDatabase
import com.mjolnir.musicplayer.data.db.getDatabaseBuilder
import com.mjolnir.musicplayer.data.metadata.DesktopMediaSource
import com.mjolnir.musicplayer.library.Library
import com.mjolnir.musicplayer.library.TrackList
import com.mjolnir.musicplayer.platform.DesktopArt
import com.mjolnir.musicplayer.player.AudioOutput
import com.mjolnir.musicplayer.player.DesktopPlayer
import com.mjolnir.musicplayer.ui.App
import com.mjolnir.musicplayer.ui.Tab
import com.mjolnir.musicplayer.ui.components.ArtLoader
import com.mjolnir.musicplayer.ui.library.LibraryAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertTrue

/** Runs the wide layout for real, without a screen, and prints pictures of it. */
class DesktopScreenshotTest {

    private object RealTimeOutput : AudioOutput {
        private var rate = 1
        override fun open(sampleRate: Int, channels: Int) { rate = sampleRate * channels * 2 }
        override fun write(buffer: ByteArray, length: Int) = Thread.sleep(length * 1000L / rate)
        override fun flush() {}
        override fun drain() {}
        override fun close() {}
    }

    @Test fun wideLayout() {
        val dir = Files.createTempDirectory("mjolnir").toFile()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val db = buildMjolnirDatabase(getDatabaseBuilder(dir))
        val settings = MemorySettings()
        val equalizer = BiquadEqualizer()
        val art = DesktopArt(File(dir, "covers"))
        val graph = AppGraph(
            Library(db, DesktopMediaSource { listOf(fixtures) }, null, scope),
            DesktopPlayer(equalizer, RealTimeOutput), ArtLoader { uri, _ -> art.decode(uri) },
            db, equalizer, settings, Preferences(settings), scope,
        )
        fun waitFor(what: String, test: () -> Boolean) {
            val end = System.currentTimeMillis() + 10_000
            while (!test()) { assertTrue(System.currentTimeMillis() < end, what); Thread.sleep(20) }
        }
        graph.library.refresh()
        waitFor("scan") { graph.library.scan.value.finishedOnce }
        graph.play(TrackList.All(), 0)
        waitFor("playback") { graph.player.state.value.isPlaying }
        runBlocking { graph.library.recordPlay(graph.player.state.value.current!!.trackId) }

        val scene = ImageComposeScene(1180, 760, Density(1f)) { App(graph, LibraryAccess(true, "", "") {}) }
        fun shoot(name: String) {
            var time = 0L
            repeat(60) { scene.render(time); time += 33_000_000; Thread.sleep(15) }
            val jpeg = scene.render(time).encodeToData(EncodedImageFormat.JPEG, 75)!!.bytes
            assertTrue(jpeg.size > 15_000, "$name looks empty")
            println("SHOT $name.jpg ${Base64.getEncoder().encodeToString(jpeg)}")
        }
        shoot("desktop-home")
        graph.navigator.select(Tab.EQ)
        graph.eq.onPresetSelected("Metal")
        shoot("desktop-eq")
        scene.close()
        graph.player.pause()
    }
}
