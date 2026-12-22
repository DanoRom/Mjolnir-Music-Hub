package com.mjolnir.musicplayer.player

import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import kotlinx.coroutines.flow.StateFlow

enum class RepeatMode { OFF, ALL, ONE }

data class PlayerState(
    /** In the order it will play. */
    val queue: List<TrackListItem> = emptyList(),
    val index: Int = -1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val repeat: RepeatMode = RepeatMode.OFF,
    val error: String? = null,
) {
    val current: TrackListItem? get() = queue.getOrNull(index)
}

/** Playback. Android runs ExoPlayer in a service, desktop a Java Sound thread. */
interface PlayerEngine {
    val state: StateFlow<PlayerState>
    /** Separate from [state] because it changes several times a second. */
    val positionMs: StateFlow<Long>

    /** Loads [queue] at [index] and [positionMs]; starts it if [play] is set. */
    fun load(queue: List<TrackListItem>, index: Int, positionMs: Long = 0, play: Boolean = true)
    /**
     * Changes the queue around the current track, which keeps playing.
     * [index] is where that same track sits in the new [queue].
     */
    fun rearrange(queue: List<TrackListItem>, index: Int)
    fun insert(at: Int, tracks: List<TrackListItem>)
    fun remove(at: Int)
    fun playAt(index: Int)
    fun togglePlayPause()
    fun pause()
    fun next()
    fun previous()
    fun seekTo(positionMs: Long)
    fun setRepeat(mode: RepeatMode)
}
