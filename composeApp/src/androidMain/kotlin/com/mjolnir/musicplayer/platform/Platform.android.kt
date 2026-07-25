package com.mjolnir.musicplayer.platform

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.mjolnir.musicplayer.audio.AudioEqualizer
import com.mjolnir.musicplayer.audio.AudioFxEqualizer
import com.mjolnir.musicplayer.audio.InMemoryEqualizer

actual fun platformName(): String = "Android"

/**
 * Provides the native audiofx DSP bound to a fresh audio session, for the
 * standalone showcase (no player attached). The real app wires the equalizer
 * to [androidx.media3.exoplayer.ExoPlayer]'s own session instead — see
 * `PlayerController` — so DSP changes are audible on actual playback.
 *
 * [AudioManager.generateAudioSessionId] must be called to mint a real session;
 * the `AUDIO_SESSION_ID_GENERATE` constant (-2) is a request sentinel, not a
 * usable session id, and cannot be passed straight to an audio effect.
 */
@Composable
actual fun rememberAudioEqualizer(): AudioEqualizer {
    val context = LocalContext.current
    return remember {
        runCatching {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val sessionId = audioManager.generateAudioSessionId()
            AudioFxEqualizer(sessionId) as AudioEqualizer
        }.getOrElse { InMemoryEqualizer() }
    }
}
