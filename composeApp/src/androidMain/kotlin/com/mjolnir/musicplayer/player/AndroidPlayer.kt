package com.mjolnir.musicplayer.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.playback.MjolnirPlaybackService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor

/** Remote control for [MjolnirPlaybackService]. Main thread only. */
class AndroidPlayer(private val context: Context) : PlayerEngine {

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()
    private val _position = MutableStateFlow(0L)
    override val positionMs: StateFlow<Long> = _position.asStateFlow()

    private val main = Handler(Looper.getMainLooper())
    private var connection: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val waiting = ArrayDeque<(MediaController) -> Unit>()

    fun connect() {
        if (connection != null) return
        val token = SessionToken(context, ComponentName(context, MjolnirPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        connection = future
        future.addListener({
            if (connection !== future) return@addListener
            val ready = runCatching { future.get() }.getOrElse {
                connection = null
                _state.value = _state.value.copy(error = "Playback could not start")
                return@addListener
            }
            controller = ready
            ready.addListener(listener)
            publish(ready, queueChanged = true)
            while (waiting.isNotEmpty()) waiting.removeFirst()(ready)
            main.post(ticker)
        }, Executor { main.post(it) })
    }

    /** Runs [action] once the service is connected and [state] is up to date. */
    fun whenReady(action: () -> Unit) = send { action() }

    /** Lets go of the service; it keeps playing on its own if music is on. */
    fun disconnect() {
        main.removeCallbacks(ticker)
        controller?.removeListener(listener)
        controller = null
        connection?.let { MediaController.releaseFuture(it) }
        connection = null
        waiting.clear()
    }

    /** Runs [command] now, or as soon as the service is connected. */
    private fun send(command: (MediaController) -> Unit) {
        val ready = controller
        if (ready != null) {
            command(ready)
        } else {
            waiting.addLast(command)
            connect()
        }
    }

    override fun load(queue: List<TrackListItem>, index: Int, positionMs: Long, play: Boolean) = send {
        it.setMediaItems(queue.map(TrackListItem::toMediaItem), index, positionMs)
        it.prepare()
        it.playWhenReady = play
    }

    override fun rearrange(queue: List<TrackListItem>, index: Int) = send {
        // Replaces everything except the current item, so playback is not interrupted.
        val items = queue.map(TrackListItem::toMediaItem)
        val current = it.currentMediaItemIndex
        it.removeMediaItems(current + 1, it.mediaItemCount)
        it.removeMediaItems(0, current)
        it.addMediaItems(items.drop(index + 1))
        it.addMediaItems(0, items.take(index))
    }

    override fun insert(at: Int, tracks: List<TrackListItem>) = send {
        it.addMediaItems(at.coerceAtMost(it.mediaItemCount), tracks.map(TrackListItem::toMediaItem))
    }

    override fun remove(at: Int) = send { it.removeMediaItem(at) }
    override fun pause() = send { it.pause() }

    override fun playAt(index: Int) = send {
        it.seekToDefaultPosition(index)
        it.prepare()
        it.play()
    }

    override fun togglePlayPause() = send {
        if (it.isPlaying) {
            it.pause()
        } else {
            if (it.playbackState == Player.STATE_IDLE) it.prepare()
            if (it.playbackState == Player.STATE_ENDED) it.seekToDefaultPosition(0)
            it.play()
        }
    }

    override fun next() = send { it.seekToNextMediaItem() }
    override fun previous() = send { it.seekToPrevious() }

    override fun seekTo(positionMs: Long) {
        _position.value = positionMs
        send { it.seekTo(positionMs) }
    }

    override fun setRepeat(mode: RepeatMode) = send {
        it.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
    }

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish(player, queueChanged = events.contains(Player.EVENT_TIMELINE_CHANGED))
        }
    }

    private val ticker = object : Runnable {
        override fun run() {
            controller?.let { if (it.isPlaying) _position.value = it.currentPosition }
            main.postDelayed(this, 400)
        }
    }

    private fun publish(player: Player, queueChanged: Boolean) {
        val queue = if (queueChanged) {
            List(player.mediaItemCount) { player.getMediaItemAt(it).toTrack() }
        } else {
            _state.value.queue
        }
        _state.value = PlayerState(
            queue = queue,
            index = if (queue.isEmpty()) -1 else player.currentMediaItemIndex,
            isPlaying = player.isPlaying,
            durationMs = player.duration.takeIf { it != C.TIME_UNSET }
                ?: queue.getOrNull(player.currentMediaItemIndex)?.durationMs ?: 0,
            repeat = when (player.repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            },
            error = player.playerError?.let { "This file cannot be played" },
        )
        _position.value = player.currentPosition
    }
}

private fun TrackListItem.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(trackId.toString())
    .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(contentUri)).build())
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artistName)
            .setAlbumTitle(albumTitle)
            .setArtworkUri(albumArtUri?.let(Uri::parse))
            .setExtras(
                Bundle().apply {
                    putLong("duration", durationMs)
                    albumId?.let { putLong("albumId", it) }
                    artistId?.let { putLong("artistId", it) }
                    putBoolean("lossless", isLossless)
                    putString("codec", codec)
                }
            )
            .build()
    )
    .build()

private fun MediaItem.toTrack() = TrackListItem(
    trackId = mediaId.toLongOrNull() ?: -1,
    contentUri = requestMetadata.mediaUri?.toString().orEmpty(),
    title = mediaMetadata.title?.toString().orEmpty(),
    durationMs = mediaMetadata.extras?.getLong("duration") ?: 0,
    isLossless = mediaMetadata.extras?.getBoolean("lossless") ?: false,
    codec = mediaMetadata.extras?.getString("codec"),
    artistName = mediaMetadata.artist?.toString(),
    albumTitle = mediaMetadata.albumTitle?.toString(),
    albumArtUri = mediaMetadata.artworkUri?.toString(),
    albumId = mediaMetadata.extras?.takeIf { it.containsKey("albumId") }?.getLong("albumId"),
    artistId = mediaMetadata.extras?.takeIf { it.containsKey("artistId") }?.getLong("artistId"),
)
