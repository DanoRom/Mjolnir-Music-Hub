package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Strict genre bucket. The metadata pipeline normalizes every incoming tag into
 * exactly one canonical genre row (see
 * [com.mjolnir.musicplayer.data.metadata.GenreClassifier]), so the library never
 * fragments into "Hard-Rock" vs "Hard Rock" vs "hardrock".
 */
@Entity(
    tableName = "genres",
    indices = [Index(value = ["canonical_name"], unique = true)],
)
data class GenreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val canonical_name: String,
    val sort_order: Int = 0,
)
