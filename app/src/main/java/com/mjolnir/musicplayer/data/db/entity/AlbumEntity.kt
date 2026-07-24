package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Album grouping. [artState] drives the background cover-art worker: only rows
 * in [ArtState.MISSING] are enqueued for a remote lookup, so re-scans stay cheap.
 */
@Entity(
    tableName = "albums",
    foreignKeys = [
        ForeignKey(
            entity = ArtistEntity::class,
            parentColumns = ["id"],
            childColumns = ["artist_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["artist_id"]),
        Index(value = ["title", "artist_id"], unique = true),
        Index(value = ["art_state"]),
    ],
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val title: String,
    val artist_id: Long,
    val year: Int? = null,

    /** Local URI of cached high-res cover art, once fetched/embedded. */
    val art_uri: String? = null,

    /** MusicBrainz Release-Group ID, used to query the Cover Art Archive. */
    val release_group_mbid: String? = null,

    /** @see ArtState */
    val art_state: Int = ArtState.MISSING,
)

/** Lifecycle of an album's cover art in the fetch pipeline. */
object ArtState {
    const val MISSING = 0     // no art known; eligible for remote fetch
    const val EMBEDDED = 1    // art was extracted from file tags
    const val FETCHED = 2     // art resolved from a remote provider
    const val UNAVAILABLE = 3 // remote lookup exhausted; do not retry
}
