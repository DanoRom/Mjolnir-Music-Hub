package com.mjolnir.musicplayer.playback

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mjolnir.musicplayer.audio.AudioFxEqualizer

/**
 * Foreground Media3 playback service (Android only).
 *
 * Owns the ExoPlayer instance and binds an [AudioFxEqualizer] to the player's
 * audio-session id, so the shared EQ UI drives the DSP that processes real
 * output. Queue management and notification styling layer on top of this.
 */
@UnstableApi
class MjolnirPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private var equalizer: AudioFxEqualizer? = null

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().also { exo ->
            equalizer = runCatching { AudioFxEqualizer(exo.audioSessionId) }.getOrNull()
        }
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        equalizer?.release()
        mediaSession?.run { player.release(); release() }
        mediaSession = null
        super.onDestroy()
    }
}
