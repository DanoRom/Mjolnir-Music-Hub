package com.mjolnir.musicplayer

import android.content.ContentValues
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mjolnir.musicplayer.platform.audioPermission
import com.mjolnir.musicplayer.player.RepeatMode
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
            assertTrue("Timed out: $what; ${app.player.state.value}; ${app.graph.library.scan.value}", System.currentTimeMillis() < end)
            Thread.sleep(100)
        }
    }

    private fun waitForText(text: String) = compose.waitUntil(20_000) {
        compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun findsPlaysAndEqualizesMusic() {
        addSong("hammer.mp3", "audio/mpeg")
        addSong("thunder.flac", "audio/flac")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // First start: no access yet.
            waitForText("Allow access")
            screenshot("1-permission")
            instrumentation.uiAutomation.grantRuntimePermission(app.packageName, audioPermission)
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)

            waitForText("Hammer Song")
            // The test songs last 4 seconds, so keep them going.
            instrumentation.runOnMainSync { app.player.setRepeat(RepeatMode.ALL) }
            compose.onNodeWithText("Hammer Song").performClick()
            waitFor("playback") { app.player.state.value.isPlaying && app.player.positionMs.value > 500 }
            assertEquals("Hammer Song", app.player.state.value.current?.title)
            assertTrue("audio goes through the equalizer", app.eqProcessor.framesProcessed > 0)
            screenshot("2-songs")

            compose.onNodeWithText("Albums").performClick()
            waitForText("Forged")
            waitFor("the cover inside thunder.flac") {
                runBlocking {
                    app.graph.library.dao.albums().single().artUri?.let { app.graph.art.load(it, 400) } != null
                }
            }
            screenshot("3-albums")

            compose.onNodeWithText("EQ").performClick()
            waitForText("BASS BOOST")
            compose.onNodeWithText("Hard Rock").performClick()
            compose.waitForIdle()
            assertEquals("Hard Rock", app.graph.eq.state.value.selectedPreset)
            assertEquals(6f, app.graph.eq.state.value.bands.first().gainDb)
            screenshot("4-equalizer")

            compose.onAllNodesWithText("The Smiths of Asgard").onFirst().performClick()
            waitForText("Queue")
            screenshot("5-now-playing")
            val before = app.player.state.value.index
            compose.onNode(hasContentDescription("Next")).performClick()
            waitFor("next track") { app.player.state.value.index != before && app.player.state.value.isPlaying }

            // Music keeps playing once the app is no longer visible.
            scenario.moveToState(Lifecycle.State.CREATED)
            val frames = app.eqProcessor.framesProcessed
            Thread.sleep(2_500)
            assertTrue("plays in the background", app.eqProcessor.framesProcessed > frames + 44_100)
        }
    }
}
