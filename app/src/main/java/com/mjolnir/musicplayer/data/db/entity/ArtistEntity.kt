package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "artists",
    indices = [
        Index(value = ["name"], unique = true),
        Index(value = ["sort_name"]),
    ],
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,

    /** "Beatles, The" — drives correct alphabetical browsing. */
    val sort_name: String,

    /** MusicBrainz Artist ID, when resolved by the art pipeline. */
    val mbid: String? = null,
)
