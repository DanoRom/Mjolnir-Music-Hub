package com.mjolnir.musicplayer.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.mjolnir.musicplayer.audio.AudioFxEqualizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owns the real Android playback pipeline.
 *
 * The equalizer is bound to `player.audioSessionId` — the session ExoPlayer
 * itself outputs through — not a separately generated one. That's the fix for
 * the earlier bug: the standalone demo used the `AUDIO_SESSION_ID_GENERATE`
 * sentinel (-2) directly as a session id, which isn't a real session and
 * isn't attached to anything actually playing. Binding to the player's own
 * session means EQ changes are audible on whatever is actually loaded.
 */
class PlayerController(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext).build()

    val equalizer: AudioFxEqualizer = AudioFxEqualizer(player.audioSessionId)

    private val _nowPlaying = MutableStateFlow<String?>(null)
    val nowPlaying: StateFlow<String?> = _nowPlaying.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }
        })
    }

    fun play(uri: Uri, title: String) {
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true
        _nowPlaying.value = title
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun release() {
        equalizer.release()
        player.release()
    }
}
