package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Strict genre bucket. The metadata pipeline normalizes every incoming tag into
 * exactly one canonical genre row (see [com.mjolnir.musicplayer.data.metadata.GenreClassifier]),
 * so the library never fragments into "Hard-Rock" vs "Hard Rock" vs "hardrock".
 */
@Entity(
    tableName = "genres",
    indices = [Index(value = ["canonical_name"], unique = true)],
)
data class GenreEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    /** Canonical bucket name, e.g. "Hard Rock", "Metal", "Blues". */
    val canonical_name: String,

    /** Ordering weight used for the genre browser (curated, not alphabetical). */
    val sort_order: Int = 0,
)
