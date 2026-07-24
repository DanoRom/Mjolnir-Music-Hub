package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val created_at: Long = System.currentTimeMillis(),
)

/**
 * Ordered membership of a track in a playlist. [position] is a float so a track
 * can be dragged between two neighbors without renumbering the whole list — an
 * important property for very large user playlists.
 */
@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlist_id", "track_id"],
    foreignKeys = [
        ForeignKey(entity = PlaylistEntity::class, parentColumns = ["id"], childColumns = ["playlist_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = TrackEntity::class, parentColumns = ["id"], childColumns = ["track_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index(value = ["playlist_id", "position"])],
)
data class PlaylistTrackCrossRef(
    val playlist_id: Long,
    val track_id: Long,
    val position: Double,
)
