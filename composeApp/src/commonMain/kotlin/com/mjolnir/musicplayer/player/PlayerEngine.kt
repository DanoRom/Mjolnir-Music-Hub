package com.mjolnir.musicplayer.player

import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import kotlinx.coroutines.flow.StateFlow

enum class RepeatMode { OFF, ALL, ONE }

data class PlayerState(
    val queue: List<TrackListItem> = emptyList(),
    val index: Int = -1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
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

    fun play(queue: List<TrackListItem>, index: Int)
    fun playAt(index: Int)
    fun togglePlayPause()
    fun next()
    fun previous()
    fun seekTo(positionMs: Long)
    fun setShuffle(on: Boolean)
    fun setRepeat(mode: RepeatMode)
}
