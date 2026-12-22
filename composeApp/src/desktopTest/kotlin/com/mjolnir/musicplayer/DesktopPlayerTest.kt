package com.mjolnir.musicplayer

import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.player.AudioOutput
import com.mjolnir.musicplayer.player.DesktopPlayer
import com.mjolnir.musicplayer.player.PcmDecoder
import com.mjolnir.musicplayer.player.PlayerState
import com.mjolnir.musicplayer.player.RepeatMode
import java.io.File
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

val fixtures = File(DesktopPlayerTest::class.java.getResource("/music/hammer.mp3")!!.toURI()).parentFile

class DesktopPlayerTest {

    /** Takes audio at about 10x real time and remembers nothing but its length. */
    private class FakeOutput : AudioOutput {
        @Volatile var bytes = 0L
        private var rate = 1
        override fun open(sampleRate: Int, channels: Int) { rate = sampleRate * channels * 2 }
        override fun write(buffer: ByteArray, length: Int) { bytes += length; Thread.sleep(length * 100L / rate) }
        override fun flush() {}
        override fun drain() {}
        override fun close() {}
    }

    private fun track(name: String, id: Long) =
        TrackListItem(id, File(fixtures, name).toURI().toString(), name, 4000, false, null, null, null, null)

    private fun decode(name: String, eq: BiquadEqualizer): Pair<Double, Double> {
        val decoder = PcmDecoder(File(fixtures, name))
        eq.configure(decoder.sampleRate, decoder.channels)
        val out = ByteArray(16 * 1024)
        var sum = 0.0
        var samples = 0L
        while (true) {
            val n = decoder.read(out, eq)
            if (n < 0) break
            for (i in 0 until n step 2) {
                val s = ((out[i + 1].toInt() shl 8) or (out[i].toInt() and 0xFF)) / 32768.0
                sum += s * s; samples++
            }
        }
        return samples.toDouble() / decoder.channels / decoder.sampleRate to 20 * log10(sqrt(sum / samples))
    }

    @Test fun allFormatsDecodeAndTheEqualizerIsAudible() {
        for ((name, seconds) in mapOf("hammer.mp3" to 4.0, "thunder.flac" to 4.0, "rain.ogg" to 4.0, "untagged.wav" to 1.0)) {
            val (length, flat) = decode(name, BiquadEqualizer())
            assertEquals(seconds, length, 0.15, name)
            assertEquals(-24.1, flat, 0.8, "$name level") // as measured by ffmpeg's volumedetect
            val cut = decode(name, BiquadEqualizer().apply { setBandGainDb(5, -12f) }).second
            assertEquals(-12.0, cut - flat, 0.6, "$name EQ effect at 1 kHz")
        }
    }

    private fun DesktopPlayer.await(what: String, test: (PlayerState) -> Boolean) {
        val end = System.currentTimeMillis() + 8000
        while (!test(state.value)) {
            assertTrue(System.currentTimeMillis() < end, "waiting for $what, state ${state.value.copy(queue = emptyList())}")
            Thread.sleep(5)
        }
    }

    @Test fun playsThroughTheQueueAndObeysControls() {
        val output = FakeOutput()
        val player = DesktopPlayer(BiquadEqualizer(), output)
        val queue = listOf(track("hammer.mp3", 1), track("missing.mp3", 2), track("thunder.flac", 3))
        player.load(queue, 0)
        player.await("start") { it.isPlaying && output.bytes > 0 }

        player.togglePlayPause()
        player.await("pause") { !it.isPlaying }
        Thread.sleep(50)
        val paused = output.bytes
        Thread.sleep(150)
        assertEquals(paused, output.bytes)

        player.seekTo(3000)
        val end = System.currentTimeMillis() + 3000
        while (abs(player.positionMs.value - 3000) > 60) { assertTrue(System.currentTimeMillis() < end); Thread.sleep(5) }

        player.togglePlayPause()
        player.await("skip over the missing file") { it.index == 2 && it.isPlaying }
        player.await("end of queue") { !it.isPlaying }

        player.setRepeat(RepeatMode.ALL)
        player.playAt(2)
        player.await("restart") { it.index == 2 && it.isPlaying }
        player.next()
        player.await("wrap around") { it.index == 0 && it.isPlaying }
        assertNotNull(player.state.value.current)

        // Editing the queue leaves the current track alone.
        player.insert(1, listOf(track("rain.ogg", 4)))
        player.await("insert") { s -> s.queue.map { it.trackId } == listOf(1L, 4L, 2L, 3L) && s.index == 0 && s.isPlaying }
        player.rearrange(listOf(queue[2], queue[0]), 1)
        player.await("rearrange") { it.queue.size == 2 && it.index == 1 && it.current?.trackId == 1L && it.isPlaying }
        player.remove(0)
        player.await("remove") { it.queue.size == 1 && it.index == 0 && it.isPlaying }

        // A restored session waits at its position until play is pressed.
        player.load(queue, 2, positionMs = 2000, play = false)
        player.await("restore") { it.index == 2 && !it.isPlaying }
        player.togglePlayPause()
        player.await("resume") { it.isPlaying }
        Thread.sleep(100)
        assertTrue(player.positionMs.value >= 1900, "resumes at ${player.positionMs.value}")
        player.pause()
    }
}
