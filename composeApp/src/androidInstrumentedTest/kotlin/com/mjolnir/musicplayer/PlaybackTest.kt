package com.mjolnir.musicplayer

import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import android.view.WindowInsets
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mjolnir.musicplayer.platform.audioPermission
import com.mjolnir.musicplayer.player.RepeatMode
import com.mjolnir.musicplayer.player.SavedQueue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Uses the app like a person would: find a song, play it, change the EQ, leave. */
@RunWith(AndroidJUnit4::class)
class PlaybackTest {

    @get:Rule val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as MjolnirApp

    private val player get() = app.graph.player

    private fun addSong(name: String, mime: String) {
        val resolver = app.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val uri = resolver.insert(collection, ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, mime)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/Test")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        })!!
        instrumentation.context.assets.open(name).use { input ->
            resolver.openOutputStream(uri)!!.use { input.copyTo(it) }
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        Thread.sleep(600)
        val dir = app.getExternalFilesDir("screenshots")!!
        val full = instrumentation.uiAutomation.takeScreenshot()
        File(dir, "$name.png").outputStream().use { full.compress(Bitmap.CompressFormat.PNG, 100, it) }
        // A small copy that the build prints to its log.
        val small = Bitmap.createScaledBitmap(full.copy(Bitmap.Config.ARGB_8888, false), 432, 432 * full.height / full.width, true)
        File(dir, "$name.jpg").outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 70, it) }
    }

    private fun waitFor(what: String, test: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!test()) {
            assertTrue("Timed out: $what; ${player.state.value}; ${app.graph.library.scan.value}", System.currentTimeMillis() < end)
            Thread.sleep(100)
        }
    }

    private fun waitForText(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun findsPlaysAndEqualizesMusic() {
        addSong("hammer.mp3", "audio/mpeg")
        addSong("thunder.flac", "audio/flac")
        instrumentation.setInTouchMode(true) // as on a phone
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // First start: no access yet.
            waitForText("Allow access")
            screenshot("1-permission")
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, audioPermission)
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)

            waitForText("Recently added")
            compose.onNodeWithText("Songs").performClick()
            waitForText("Search songs, artists, albums")
            waitForText("Hammer Song")
            // The test songs last 4 seconds, so keep them going.
            instrumentation.runOnMainSync { player.setRepeat(RepeatMode.ALL) }
            compose.onAllNodesWithText("Hammer Song").onFirst().performClick()
            waitFor("playback") { player.state.value.isPlaying && player.positionMs.value > 500 }
            assertTrue("audio goes through the equalizer", app.eqProcessor.framesProcessed > 0)
            screenshot("2-songs")

            compose.onNodeWithContentDescription("More options for Ándale Thunder").performClick()
            waitForText("Add to playlist")
            screenshot("3-menu")
            compose.onNodeWithText("Add to playlist").performClick()
            compose.onNodeWithText("New playlist").performClick()
            fun keyboardOpen(): Boolean {
                var open = false
                scenario.onActivity { open = it.window.decorView.rootWindowInsets.isVisible(WindowInsets.Type.ime()) }
                return open
            }
            // Type only once the keyboard is up, as a person would; the emulator can be slow.
            val giveUp = System.currentTimeMillis() + 15_000
            while (!keyboardOpen() && System.currentTimeMillis() < giveUp) Thread.sleep(100)
            compose.onAllNodes(hasSetTextAction()).onLast().performTextInput("Thunder mix")
            compose.onNodeWithText("Create").performClick()
            waitFor("the new playlist") { runBlocking { app.graph.library.dao.playlists().any { it.name == "Thunder mix" && it.trackCount == 1 } } }
            waitFor("the keyboard to close") { !keyboardOpen() }
            waitFor("a counted play") { runBlocking { app.graph.library.dao.playedCount() } > 0 }

            compose.onNodeWithText("Home").performClick()
            waitForText("Recently played")
            waitFor("the cover inside thunder.flac") {
                runBlocking {
                    app.graph.library.dao.albums().single().artUri?.let { app.graph.art.load(it, 400) } != null
                }
            }
            screenshot("4-home")

            compose.onNodeWithText("Equalizer").performClick()
            waitForText("Bass boost")
            compose.onNodeWithText("Hard Rock").performClick()
            compose.waitForIdle()
            assertEquals("Hard Rock", app.graph.eq.state.value.selectedPreset)
            assertEquals(6f, app.graph.eq.state.value.bands.first().gainDb)
            screenshot("5-equalizer")

            compose.onNodeWithContentDescription("Settings").performClick()
            waitForText("Privacy")
            screenshot("6-settings")
            instrumentation.runOnMainSync { app.graph.navigator.back() }

            instrumentation.runOnMainSync { app.graph.navigator.playerOpen = true }
            waitForText("Now playing")
            instrumentation.runOnMainSync { player.pause() } // or the next song comes on meanwhile
            waitFor("pause") { !player.state.value.isPlaying }
            val loved = player.state.value.current?.trackId
            compose.onNodeWithContentDescription("Add to favorites").performClick()
            waitFor("the favorite") { app.graph.library.favorites.value == setOf(loved) }
            compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Remove from favorites")).fetchSemanticsNodes().isNotEmpty() }
            screenshot("7-now-playing")
            instrumentation.runOnMainSync { player.togglePlayPause() }
            waitFor("resuming") { player.state.value.isPlaying }
            val before = player.state.value.index
            compose.onAllNodes(hasContentDescription("Next")).onLast().performClick()
            waitFor("next track") { player.state.value.index != before && player.state.value.isPlaying }

            // Stay on one song, so that only shuffling can change anything.
            instrumentation.runOnMainSync { player.setRepeat(RepeatMode.ONE) }
            waitFor("repeating one") { player.state.value.repeat == RepeatMode.ONE }
            val current = player.state.value.current?.trackId
            instrumentation.runOnMainSync { player.toggleShuffle() }
            waitFor("shuffle without a break") { player.state.value.index == 0 && player.state.value.current?.trackId == current && player.state.value.isPlaying }
            waitFor("the queue to be remembered") { SavedQueue.read(app.settings)?.ids?.toSet() == player.state.value.queue.map { it.trackId }.toSet() }

            // Music keeps playing once the app is no longer visible.
            scenario.moveToState(Lifecycle.State.CREATED)
            val frames = app.eqProcessor.framesProcessed
            Thread.sleep(2_500)
            assertTrue("plays in the background", app.eqProcessor.framesProcessed > frames + 44_100)
        }
    }
}
