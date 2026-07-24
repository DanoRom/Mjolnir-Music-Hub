package com.mjolnir.musicplayer.data.db.relation

/**
 * Lightweight projection used by list screens. Contains only the columns a row
 * actually renders, so paged queries stay narrow and fast on large libraries.
 */
data class TrackListItem(
    val trackId: Long,
    val title: String,
    val durationMs: Long,
    val isLossless: Boolean,
    val codec: String?,
    val artistName: String?,
    val albumTitle: String?,
    val albumArtUri: String?,
)
