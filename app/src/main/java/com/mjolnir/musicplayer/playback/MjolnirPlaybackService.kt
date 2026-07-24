package com.mjolnir.musicplayer.playback

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mjolnir.musicplayer.audio.EqualizerController

/**
 * Foreground Media3 playback service.
 *
 * Owns the ExoPlayer instance and binds the [EqualizerController] to the
 * player's audio-session id, so the DSP chain (multi-band EQ + bass boost)
 * processes the actual output. The Compose Equalizer UI drives this controller
 * through the shared session.
 *
 * This is the wiring skeleton; queue management and notification styling are
 * layered on top as the player feature set fills in.
 */
@UnstableApi
class MjolnirPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    val equalizer = EqualizerController()

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this).build().also { exo ->
            // Route audio through the native DSP effects.
            equalizer.attach(exo.audioSessionId)
        }
        mediaSession = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        equalizer.release()
        mediaSession?.run { player.release(); release() }
        mediaSession = null
        super.onDestroy()
    }
}
