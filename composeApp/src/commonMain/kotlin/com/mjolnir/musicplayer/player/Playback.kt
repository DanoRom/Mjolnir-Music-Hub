package com.mjolnir.musicplayer.player

import com.mjolnir.musicplayer.SettingsStore
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.data.metadata.nowMillis
import com.mjolnir.musicplayer.library.Library
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * What the interface controls: the [PlayerEngine] plus shuffle, the sleep timer
 * and picking up where the user left off. Main thread only.
 */
class Playback(
    private val engine: PlayerEngine,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
) : PlayerEngine by engine {

    private val _shuffle = MutableStateFlow(settings.get(SHUFFLE) == "true")
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()

    /** Track ids in the order they had before shuffling. */
    private var unshuffled: List<Long> = emptyList()

    private var sleepJob: Job? = null
    private val _sleepAt = MutableStateFlow<Long?>(null)
    /** When the sleep timer pauses the music, in wall-clock milliseconds. */
    val sleepAt: StateFlow<Long?> = _sleepAt.asStateFlow()

    fun play(queue: List<TrackListItem>, index: Int) {
        unshuffled = queue.map { it.trackId }
        if (_shuffle.value) load(shuffled(queue, index), 0) else load(queue, index)
    }

    /**
     * Shuffling really reorders the queue, so the queue on screen is always
     * what plays next.
     */
    fun toggleShuffle() {
        val on = !_shuffle.value
        _shuffle.value = on
        settings.put(SHUFFLE, on.toString())
        val s = state.value
        val current = s.current ?: return
        if (on) {
            unshuffled = s.queue.map { it.trackId }
            rearrange(shuffled(s.queue, s.index), 0)
        } else {
            val restored = restoreOrder(s.queue, s.index, unshuffled)
            rearrange(restored, restored.indexOfFirst { it === current })
        }
    }

    fun playNext(tracks: List<TrackListItem>) = enqueue(state.value.index + 1, tracks)
    fun addToQueue(tracks: List<TrackListItem>) = enqueue(state.value.queue.size, tracks)

    private fun enqueue(at: Int, tracks: List<TrackListItem>) {
        if (tracks.isEmpty()) return
        if (state.value.current == null) play(tracks, 0) else insert(at, tracks)
    }

    fun sleepIn(minutes: Int?) {
        sleepJob?.cancel()
        _sleepAt.value = null
        if (minutes == null) return
        _sleepAt.value = nowMillis() + minutes * 60_000L
        sleepJob = scope.launch {
            delay(minutes * 60_000L)
            pause()
            _sleepAt.value = null
        }
    }

    /** Brings back the last queue, paused, unless something is loaded already. */
    fun restoreSession(library: Library) {
        val saved = SavedQueue.read(settings) ?: return
        scope.launch {
            val tracks = library.tracks(saved.ids)
            val currentId = saved.ids.getOrNull(saved.index)
            val index = tracks.indexOfFirst { it.trackId == currentId }
            if (tracks.isEmpty() || state.value.queue.isNotEmpty()) return@launch
            load(tracks, index.coerceAtLeast(0), if (index >= 0) saved.positionMs else 0, play = false)
        }
    }

    companion object {
        private const val SHUFFLE = "shuffle"

        /** The current track first, everything else at random. */
        internal fun shuffled(queue: List<TrackListItem>, index: Int): List<TrackListItem> {
            val rest = queue.toMutableList()
            val current = rest.removeAt(index)
            rest.shuffle()
            return listOf(current) + rest
        }

        /** Undoes [shuffled]. Tracks queued since then go right after the current one. */
        internal fun restoreOrder(queue: List<TrackListItem>, index: Int, original: List<Long>): List<TrackListItem> {
            val current = queue[index]
            val others = queue.filterIndexed { i, _ -> i != index }
            val left = others.groupByTo(HashMap()) { it.trackId }
            var placed = false
            val ordered = original.mapNotNull { id ->
                if (!placed && id == current.trackId) { placed = true; current } else left[id]?.removeFirstOrNull()
            }.toMutableList()
            if (!placed) ordered.add(0, current)
            val extras = others.filter { left[it.trackId]?.removeFirstOrNull() != null }
            ordered.addAll(ordered.indexOfFirst { it === current } + 1, extras)
            return ordered
        }
    }
}

/** The queue as remembered between two runs of the app. */
class SavedQueue(val ids: List<Long>, val index: Int, val positionMs: Long) {
    fun write(settings: SettingsStore) {
        settings.put("queue", ids.joinToString(","))
        writePosition(settings, index, positionMs)
    }

    companion object {
        fun writePosition(settings: SettingsStore, index: Int, positionMs: Long) =
            settings.put("queuePosition", "$index,$positionMs")

        fun read(settings: SettingsStore): SavedQueue? {
            val ids = settings.get("queue")?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()
            val position = settings.get("queuePosition")?.split(',').orEmpty()
            if (ids.isEmpty()) return null
            return SavedQueue(
                ids,
                position.getOrNull(0)?.toIntOrNull() ?: 0,
                position.getOrNull(1)?.toLongOrNull() ?: 0,
            )
        }
    }
}

/**
 * Decides when a track counts as listened to: after 30 seconds, or half of a
 * short one. Skipping ahead does not count. Feed it about once a second.
 */
class PlayCounter(private val onPlayed: (trackId: Long) -> Unit) {
    private var trackId = -1L
    private var lastPosition = 0L
    private var heard = 0L
    private var counted = false

    fun tick(trackId: Long, positionMs: Long, durationMs: Long) {
        val restarted = positionMs + 1000 < lastPosition && positionMs < 3000
        if (trackId != this.trackId || restarted) {
            this.trackId = trackId
            heard = positionMs.coerceIn(0, 2000)
            counted = false
        } else {
            val step = positionMs - lastPosition
            if (step in 1..3000) heard += step
        }
        lastPosition = positionMs
        val needed = if (durationMs > 0) minOf(30_000, durationMs / 2) else 30_000
        if (!counted && heard >= needed) {
            counted = true
            onPlayed(trackId)
        }
    }
}
