package com.mjolnir.musicplayer

import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.audio.SpectrumTap
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.library.Library
import com.mjolnir.musicplayer.library.TrackList
import com.mjolnir.musicplayer.player.Playback
import com.mjolnir.musicplayer.player.PlayerEngine
import com.mjolnir.musicplayer.ui.Navigator
import com.mjolnir.musicplayer.ui.components.ArtLoader
import com.mjolnir.musicplayer.ui.equalizer.EqualizerViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Small persistent key/value storage. */
interface SettingsStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

/** Everything the UI works with. One instance per process, built per platform. */
class AppGraph(
    val library: Library,
    engine: PlayerEngine,
    val art: ArtLoader,
    db: MjolnirDatabase,
    equalizer: BiquadEqualizer,
    settings: SettingsStore,
    val preferences: Preferences,
    val scope: CoroutineScope,
) {
    val player = Playback(engine, settings, scope)
    val eq = EqualizerViewModel(equalizer, settings, db.eqPresetDao(), scope)
    val spectrum: SpectrumTap = equalizer.spectrum
    val navigator = Navigator(preferences)

    /**
     * Plays [list] from [index]. Only a window around the track is queued, so
     * starting a song from a 100,000-track list is as quick as from an album.
     */
    fun play(list: TrackList, index: Int) {
        scope.launch {
            val start = (index - QUEUE_BEFORE).coerceAtLeast(0)
            val queue = library.page(list, start, QUEUE_SIZE)
            if (queue.isNotEmpty()) player.play(queue, (index - start).coerceAtMost(queue.lastIndex))
        }
    }

    fun shuffleAll() {
        scope.launch {
            val queue = library.dao.randomTracks(QUEUE_SIZE)
            if (queue.isNotEmpty()) player.play(queue, 0)
        }
    }

    /** Runs [action] with all tracks of [list], up to the size of a queue. */
    fun withTracks(list: TrackList, action: suspend (List<TrackListItem>) -> Unit) {
        scope.launch { action(library.page(list, 0, QUEUE_SIZE)) }
    }

    private companion object {
        const val QUEUE_SIZE = 1000
        const val QUEUE_BEFORE = 200
    }
}
