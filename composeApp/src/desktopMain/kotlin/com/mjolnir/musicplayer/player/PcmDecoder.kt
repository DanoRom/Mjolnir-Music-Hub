package com.mjolnir.musicplayer.player

import com.mjolnir.musicplayer.audio.BiquadEqualizer
import java.io.File
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem

/** Decodes a file to 16-bit little-endian PCM, applying the equalizer on the way. */
class PcmDecoder(file: File) {

    private val stream: AudioInputStream = open(file)
    val sampleRate: Int = stream.format.sampleRate.toInt()
    val channels: Int = stream.format.channels
    private val sampleBytes = stream.format.sampleSizeInBits / 8
    private val bigEndian = stream.format.isBigEndian
    private val frameBytes = sampleBytes * channels
    private val scale = 1.0 / (1L shl (stream.format.sampleSizeInBits - 1))

    private val input = ByteArray(frameBytes * 2048)
    private val frame = DoubleArray(channels)
    private var framesRead = 0L
    val positionMs: Long get() = framesRead * 1000 / sampleRate

    /** Fills [out] and returns the byte count, or -1 at the end of the file. */
    fun read(out: ByteArray, equalizer: BiquadEqualizer): Int {
        val wanted = minOf(2048, out.size / (2 * channels))
        val frames = fill(wanted)
        if (frames == 0) return -1
        equalizer.beginBlock()
        var o = 0
        for (f in 0 until frames) {
            for (ch in 0 until channels) frame[ch] = sample((f * channels + ch) * sampleBytes) * scale
            equalizer.processFrame(frame)
            for (ch in 0 until channels) {
                val value = Math.round(frame[ch] * 32768.0).coerceIn(-32768L, 32767L).toInt()
                out[o++] = value.toByte()
                out[o++] = (value shr 8).toByte()
            }
        }
        return o
    }

    /** These decoders cannot jump, so skipping means decoding and discarding. */
    fun skipTo(ms: Long) {
        val target = ms * sampleRate / 1000
        while (framesRead < target) {
            if (fill(minOf(2048L, target - framesRead).toInt()) == 0) return
        }
    }

    fun close() { runCatching { stream.close() } }

    private fun fill(frames: Int): Int {
        val wanted = frames * frameBytes
        var got = 0
        var empty = 0
        while (got < wanted) {
            val n = stream.read(input, got, wanted - got)
            if (n < 0) break
            // The Ogg decoder returns 0 while it is still reading headers. That
            // is not the end, but a damaged file must not loop here forever.
            if (n == 0 && ++empty > 10_000) break
            if (n > 0) empty = 0
            got += n
        }
        val whole = got / frameBytes
        framesRead += whole
        return whole
    }

    private fun sample(at: Int): Int {
        var value = 0
        for (i in 0 until sampleBytes) {
            val byte = input[at + if (bigEndian) i else sampleBytes - 1 - i].toInt()
            value = if (i == 0) byte else (value shl 8) or (byte and 0xFF)
        }
        return value
    }

    private companion object {
        fun open(file: File): AudioInputStream {
            val source = AudioSystem.getAudioInputStream(file)
            val format = source.format
            if (format.encoding == AudioFormat.Encoding.PCM_SIGNED) return source
            val bits = format.sampleSizeInBits.takeIf { it == 16 || it == 24 } ?: 16
            return AudioSystem.getAudioInputStream(
                AudioFormat(
                    AudioFormat.Encoding.PCM_SIGNED, format.sampleRate, bits,
                    format.channels, format.channels * bits / 8, format.sampleRate, false,
                ),
                source,
            )
        }
    }
}
