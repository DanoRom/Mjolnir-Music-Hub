package com.mjolnir.musicplayer.data.db.relation

/** Only the columns a list row and the player need, so queries stay narrow. */
data class TrackListItem(
    val trackId: Long,
    val contentUri: String,
    val title: String,
    val durationMs: Long,
    val isLossless: Boolean,
    val codec: String?,
    val artistName: String?,
    val albumTitle: String?,
    val albumArtUri: String?,
    val albumId: Long? = null,
    val artistId: Long? = null,
)

data class AlbumRow(
    val id: Long,
    val title: String,
    val artistName: String,
    val year: Int?,
    val artUri: String?,
    val trackCount: Int,
)

data class ArtistRow(val id: Long, val name: String, val trackCount: Int)

data class GenreRow(val id: Long, val name: String, val trackCount: Int)

/** What a re-scan needs to know about a track that is already indexed. */
data class KnownTrack(
    val id: Long,
    val uri: String,
    val modified: Long,
    val added: Long,
    val plays: Int,
    val lastPlayed: Long,
    val rating: Int,
)

data class PlaylistRow(val id: Long, val name: String, val trackCount: Int, val artUri: String?)
