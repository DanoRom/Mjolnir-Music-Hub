package com.mjolnir.musicplayer.player

import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.net.URI
import java.util.concurrent.LinkedBlockingQueue
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine

/** Where decoded audio goes. Replaceable so tests need no sound card. */
interface AudioOutput {
    fun open(sampleRate: Int, channels: Int)
    fun write(buffer: ByteArray, length: Int)
    /** Drops what is still buffered. */
    fun flush()
    /** Plays what is still buffered. */
    fun drain()
    fun close()
}

class SoundCardOutput : AudioOutput {
    private var line: SourceDataLine? = null
    override fun open(sampleRate: Int, channels: Int) {
        val format = AudioFormat(sampleRate.toFloat(), 16, channels, true, false)
        if (line?.format?.matches(format) == true) return
        close()
        line = AudioSystem.getSourceDataLine(format).apply {
            open(format, sampleRate * channels * 2 / 5) // 200 ms keeps the EQ responsive
            start()
        }
    }
    override fun write(buffer: ByteArray, length: Int) { line?.write(buffer, 0, length) }
    override fun flush() { line?.flush() }
    override fun drain() { line?.drain() }
    override fun close() { line?.close(); line = null }
}

/**
 * Desktop playback: Java Sound with MP3, FLAC and Ogg decoders, everything run
 * through the shared [BiquadEqualizer]. One thread owns decoder and output; the
 * public methods only send it commands.
 */
class DesktopPlayer(
    private val equalizer: BiquadEqualizer,
    private val output: AudioOutput = SoundCardOutput(),
) : PlayerEngine {

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()
    private val _position = MutableStateFlow(0L)
    override val positionMs: StateFlow<Long> = _position.asStateFlow()

    private val commands = LinkedBlockingQueue<() -> Unit>()

    // Everything below belongs to the player thread.
    private var decoder: PcmDecoder? = null
    private var failures = 0

    init {
        Thread(::loop, "player").apply { isDaemon = true; priority = Thread.MAX_PRIORITY }.start()
    }

    override fun load(queue: List<TrackListItem>, index: Int, positionMs: Long, play: Boolean) = send {
        failures = 0
        _state.update { it.copy(queue = queue, index = index) }
        if (play) {
            start(index)
        } else {
            closeDecoder()
            _state.update { it.copy(isPlaying = false, durationMs = queue[index].durationMs, error = null) }
        }
        if (positionMs > 0) seek(positionMs)
    }

    override fun rearrange(queue: List<TrackListItem>, index: Int) = send {
        _state.update { it.copy(queue = queue, index = index) }
    }

    override fun insert(at: Int, tracks: List<TrackListItem>) = send {
        _state.update {
            val to = at.coerceIn(0, it.queue.size)
            it.copy(
                queue = it.queue.toMutableList().apply { addAll(to, tracks) },
                index = if (to <= it.index) it.index + tracks.size else it.index,
            )
        }
    }

    override fun remove(at: Int) = send {
        val s = _state.value
        if (at !in s.queue.indices) return@send
        val queue = s.queue.toMutableList().apply { removeAt(at) }
        when {
            at < s.index -> _state.update { it.copy(queue = queue, index = s.index - 1) }
            at > s.index -> _state.update { it.copy(queue = queue) }
            queue.isEmpty() -> {
                closeDecoder()
                _state.update { PlayerState(repeat = it.repeat) }
            }
            else -> {
                val index = at.coerceAtMost(queue.lastIndex)
                _state.update { it.copy(queue = queue, index = index) }
                if (s.isPlaying) start(index) else closeDecoder()
            }
        }
    }

    override fun playAt(index: Int) = send { failures = 0; start(index) }

    override fun togglePlayPause() = send {
        val s = _state.value
        when {
            s.current == null -> Unit
            decoder == null -> { // restored, finished or failed
                val from = _position.value.takeIf { it < s.durationMs - 1000 } ?: 0
                start(s.index)
                if (from > 0) seek(from)
            }
            else -> {
                if (s.isPlaying) output.flush()
                _state.update { it.copy(isPlaying = !s.isPlaying) }
            }
        }
    }

    override fun pause() = send { if (_state.value.isPlaying) { output.flush(); _state.update { it.copy(isPlaying = false) } } }
    override fun next() = send { step(1, automatic = false) }
    override fun previous() = send { if (_position.value > 3000) seek(0) else step(-1, automatic = false) }
    override fun seekTo(positionMs: Long) = send { seek(positionMs) }
    override fun setRepeat(mode: RepeatMode) = send { _state.update { it.copy(repeat = mode) } }

    private fun send(command: () -> Unit) { commands.put(command) }

    private fun loop() {
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val playing = decoder != null && _state.value.isPlaying
            var command = if (playing) commands.poll() else commands.take()
            while (command != null) {
                runCatching(command)
                command = commands.poll()
            }
            val current = decoder ?: continue
            if (!_state.value.isPlaying) continue
            try {
                val length = current.read(buffer, equalizer)
                if (length < 0) {
                    step(1, automatic = true)
                } else {
                    output.write(buffer, length)
                    _position.value = current.positionMs
                }
            } catch (e: Exception) {
                fail()
            }
        }
    }

    private fun closeDecoder() {
        decoder?.close()
        decoder = null
        output.flush()
        _position.value = 0
    }

    private fun start(index: Int) {
        val track = _state.value.queue.getOrNull(index) ?: return
        closeDecoder()
        _state.update { it.copy(index = index, durationMs = track.durationMs, error = null) }
        try {
            val opened = PcmDecoder(File(URI(track.contentUri)))
            decoder = opened
            output.open(opened.sampleRate, opened.channels)
            equalizer.configure(opened.sampleRate, opened.channels)
            _state.update { it.copy(isPlaying = true) }
            failures = 0
        } catch (e: Exception) {
            fail()
        }
    }

    /** Skips an unreadable file, but stops after several in a row. */
    private fun fail() {
        decoder?.close()
        decoder = null
        if (++failures <= 5 && step(1, automatic = false)) return
        _state.update { it.copy(isPlaying = false, error = "This file cannot be played") }
    }

    private fun step(delta: Int, automatic: Boolean): Boolean {
        val s = _state.value
        if (automatic && s.repeat == RepeatMode.ONE) { start(s.index); return true }
        var at = s.index + delta
        if (at !in s.queue.indices) {
            if (s.repeat != RepeatMode.ALL || s.queue.isEmpty()) {
                if (automatic) { // end of the queue
                    output.drain()
                    decoder?.close()
                    decoder = null
                    _state.update { it.copy(isPlaying = false) }
                }
                return false
            }
            at = at.mod(s.queue.size)
        }
        // Without this, buffered audio of a finished track would be cut off.
        if (automatic) output.drain()
        start(at)
        return true
    }

    private fun seek(positionMs: Long) {
        val s = _state.value
        val track = s.current ?: return
        if (decoder == null) { // not started yet; playing will begin here
            _position.value = positionMs
            return
        }
        try {
            decoder?.close()
            val opened = PcmDecoder(File(URI(track.contentUri)))
            decoder = opened
            opened.skipTo(positionMs)
            output.flush()
            equalizer.configure(opened.sampleRate, opened.channels)
            _position.value = opened.positionMs
        } catch (e: Exception) {
            fail()
        }
    }
}
