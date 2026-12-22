package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions

/**
 * Full-text mirror of the searchable columns of [TrackEntity]. Keeping search in
 * an FTS4 table lets the global search box stay instant even at 100k+ tracks,
 * where a `LIKE '%q%'` scan of the base table would stall the UI.
 */
@Fts4(contentEntity = TrackEntity::class, tokenizer = FtsOptions.TOKENIZER_UNICODE61)
@Entity(tableName = "tracks_fts")
data class TrackFts(
    val search_text: String,
)
