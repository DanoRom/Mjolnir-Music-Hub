package com.mjolnir.musicplayer

import com.mjolnir.musicplayer.data.db.relation.TrackListItem
import com.mjolnir.musicplayer.player.PlayCounter
import com.mjolnir.musicplayer.player.Playback
import com.mjolnir.musicplayer.player.SavedQueue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertSame

class MemorySettings : SettingsStore {
    private val values = HashMap<String, String>()
    override fun get(key: String) = values[key]
    override fun put(key: String, value: String) { values[key] = value }
}

class PlaybackLogicTest {
    private fun track(id: Long) = TrackListItem(id, "", "Song $id", 0, false, null, null, null, null)
    private fun List<TrackListItem>.ids() = map { it.trackId }

    @Test fun shuffleKeepsTheCurrentTrackAndCanBeUndone() {
        val queue = (1L..50L).map(::track)
        val shuffled = Playback.shuffled(queue, 20)
        assertSame(queue[20], shuffled[0])
        assertEquals(queue.toSet(), shuffled.toSet())
        assertNotEquals(queue.ids(), shuffled.ids())

        // Meanwhile: moved on to the 6th track, one song removed, two added.
        val edited = shuffled.toMutableList().apply { removeAt(9); add(6, track(99)); add(track(3)) }
        val restored = Playback.restoreOrder(edited, 5, queue.ids())
        assertEquals(edited.size, restored.size)
        val at = restored.indexOfFirst { it === edited[5] }
        assertEquals(setOf(99L, 3L), restored.subList(at + 1, at + 3).ids().toSet())
        assertEquals(queue.ids() - shuffled[9].trackId, restored.filterIndexed { i, _ -> i != at + 1 && i != at + 2 }.ids())
    }

    @Test fun aPlayCountsOncePerListenAndNotForSkipping() {
        val played = mutableListOf<Long>()
        val counter = PlayCounter { played += it }
        for (s in 0..29L) counter.tick(1, s * 1000, 200_000)
        assertEquals(emptyList(), played)
        for (s in 30..199L) counter.tick(1, s * 1000, 200_000)
        assertEquals(listOf(1L), played)
        for (s in 0..40L) counter.tick(1, s * 1000, 200_000) // repeated
        assertEquals(listOf(1L, 1L), played)
        counter.tick(2, 0, 200_000)
        for (s in 0..9L) counter.tick(2, 150_000 + s * 1000, 200_000) // jumped to the end
        for (s in 0..3L) counter.tick(3, s * 1000, 5_000) // short one
        assertEquals(listOf(1L, 1L, 3L), played)
    }

    @Test fun theQueueSurvivesARestart() {
        val settings = MemorySettings()
        assertEquals(null, SavedQueue.read(settings))
        SavedQueue(listOf(5, 7, 9), 1, 1234).write(settings)
        SavedQueue.writePosition(settings, 2, 5678)
        val saved = SavedQueue.read(settings)!!
        assertEquals(listOf(5L, 7L, 9L), saved.ids)
        assertEquals(2, saved.index)
        assertEquals(5678, saved.positionMs)
    }
}
