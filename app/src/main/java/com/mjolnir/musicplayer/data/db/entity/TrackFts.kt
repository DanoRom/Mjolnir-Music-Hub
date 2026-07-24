package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.Fts4

/**
 * Full-text mirror of the searchable columns of [TrackEntity]. Keeping search in
 * an FTS4 table lets the global search box stay instant even at 100k+ tracks,
 * where a `LIKE '%q%'` scan of the base table would stall the UI.
 *
 * `content = TrackEntity` makes this an external-content FTS table: it stores
 * only the inverted index and reads the actual values from `tracks`, so it adds
 * almost no storage overhead. The scanner keeps it in sync on insert/update.
 */
@Fts4(contentEntity = TrackEntity::class)
@Entity(tableName = "tracks_fts")
data class TrackFts(
    val title: String,
    val title_key: String,
)
