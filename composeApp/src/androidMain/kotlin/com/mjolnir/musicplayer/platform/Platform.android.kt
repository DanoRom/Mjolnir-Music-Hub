package com.mjolnir.musicplayer.platform

import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mjolnir.musicplayer.audio.AudioEqualizer
import com.mjolnir.musicplayer.audio.AudioFxEqualizer
import com.mjolnir.musicplayer.audio.InMemoryEqualizer

actual fun platformName(): String = "Android"

/**
 * Provides the native audiofx DSP bound to a fresh audio session. In the full
 * app this session id comes from the ExoPlayer playback session; here we mint
 * one so the EQ surface is live standalone. Falls back to an in-memory model if
 * the device/emulator can't create the effect.
 */
@Composable
actual fun rememberAudioEqualizer(): AudioEqualizer = remember {
    runCatching {
        val sessionId = AudioManager.AUDIO_SESSION_ID_GENERATE
        AudioFxEqualizer(sessionId) as AudioEqualizer
    }.getOrElse { InMemoryEqualizer() }
}
