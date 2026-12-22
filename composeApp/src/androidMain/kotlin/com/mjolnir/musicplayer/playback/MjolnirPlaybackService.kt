package com.mjolnir.musicplayer.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.mjolnir.musicplayer.MainActivity
import com.mjolnir.musicplayer.MjolnirApp
import com.mjolnir.musicplayer.audio.EqRenderersFactory
import com.mjolnir.musicplayer.player.PlayCounter
import com.mjolnir.musicplayer.player.SavedQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays music, also with the app in the background or the screen off, and
 * provides the media notification, lock-screen and headset controls.
 */
@OptIn(UnstableApi::class)
class MjolnirPlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private val app get() = application as MjolnirApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this, EqRenderersFactory(this, app.eqProcessor))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true) // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.addListener(SkipBrokenTracks(player))
        player.addListener(rememberQueue(player))
        countPlays(player)
        session = MediaSession.Builder(this, player)
            .setCallback(ResolveUris)
            .setSessionActivity(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            )
            .build()
    }

    /** Stores the queue so the next start can continue here. */
    private fun rememberQueue(player: Player) = object : Player.Listener {
        override fun onEvents(p: Player, events: Player.Events) {
            if (player.mediaItemCount == 0) return
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) {
                val ids = List(player.mediaItemCount) { player.getMediaItemAt(it).mediaId.toLongOrNull() ?: -1 }
                SavedQueue(ids, player.currentMediaItemIndex, player.currentPosition).write(app.settings)
            } else if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_POSITION_DISCONTINUITY)) {
                savePosition(player)
            }
        }
    }

    private fun savePosition(player: Player) =
        SavedQueue.writePosition(app.settings, player.currentMediaItemIndex, player.currentPosition)

    /** Runs here and not in the interface, which may be closed while music plays. */
    private fun countPlays(player: Player) {
        val counter = PlayCounter { id -> app.scope.launch { app.graph.library.recordPlay(id) } }
        scope.launch {
            var ticks = 0
            while (true) {
                delay(1000)
                if (!player.isPlaying) continue
                val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: continue
                counter.tick(id, player.currentPosition, player.duration)
                if (++ticks % 10 == 0) savePosition(player)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    /** Playable URIs are not passed between processes, so they travel as request metadata. */
    private object ResolveUris : MediaSession.Callback {
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
            mediaItems
                .filter { it.requestMetadata.mediaUri?.scheme == "content" }
                .map { it.buildUpon().setUri(it.requestMetadata.mediaUri).build() }
                .toMutableList()
        )
    }

    /** One unreadable file should not stop the music; several in a row should. */
    private class SkipBrokenTracks(private val player: Player) : Player.Listener {
        private var failures = 0

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) failures = 0
        }

        override fun onPlayerError(error: PlaybackException) {
            if (++failures > 5 || !player.hasNextMediaItem()) return
            player.seekToNextMediaItem()
            player.prepare()
        }
    }
}
