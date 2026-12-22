package com.mjolnir.musicplayer.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

/** Runs everything ExoPlayer plays through the shared [BiquadEqualizer]. */
@OptIn(UnstableApi::class)
class EqAudioProcessor(private val equalizer: BiquadEqualizer) : BaseAudioProcessor() {

    private var frame = DoubleArray(0)

    /** Frames processed so far; lets tests confirm that audio really flows. */
    @Volatile var framesProcessed = 0L
        private set

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        if (inputAudioFormat.sampleRate <= 0) return
        frame = DoubleArray(inputAudioFormat.channelCount)
        equalizer.configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytes = inputBuffer.remaining()
        if (bytes == 0) return
        val output = replaceOutputBuffer(bytes)
        equalizer.beginBlock()
        val channels = frame.size
        val frames = bytes / (2 * channels)
        repeat(frames) {
            for (ch in 0 until channels) frame[ch] = inputBuffer.short / 32768.0
            equalizer.processFrame(frame)
            for (ch in 0 until channels) {
                output.putShort(Math.round(frame[ch] * 32768.0).coerceIn(-32768L, 32767L).toInt().toShort())
            }
        }
        output.flip()
        framesProcessed += frames
    }
}

@OptIn(UnstableApi::class)
class EqRenderersFactory(context: Context, private val processor: EqAudioProcessor) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setAudioProcessors(arrayOf<AudioProcessor>(processor))
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .build()
}
