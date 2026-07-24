package com.mjolnir.musicplayer.data.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mjolnir.musicplayer.data.db.entity.TrackEntity
import com.mjolnir.musicplayer.data.db.relation.TrackListItem

@Dao
interface TrackDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(tracks: List<TrackEntity>): List<Long>

    @Update
    suspend fun update(track: TrackEntity)

    /**
     * Paged library listing joined to album/artist/genre display names.
     * Returned as a [PagingSource] so a 100k-row library is never fully loaded —
     * Room fetches only the pages the list actually scrolls to.
     */
    @Query(
        """
        SELECT t.id AS trackId, t.title AS title, t.duration_ms AS durationMs,
               t.is_lossless AS isLossless, t.codec AS codec,
               ar.name AS artistName, al.title AS albumTitle,
               al.art_uri AS albumArtUri
        FROM tracks t
        LEFT JOIN albums al ON al.id = t.album_id
        LEFT JOIN artists ar ON ar.id = t.artist_id
        ORDER BY t.title_key ASC
        """
    )
    fun pagingAllByTitle(): PagingSource<Int, TrackListItem>

    @Query(
        """
        SELECT t.id AS trackId, t.title AS title, t.duration_ms AS durationMs,
               t.is_lossless AS isLossless, t.codec AS codec,
               ar.name AS artistName, al.title AS albumTitle,
               al.art_uri AS albumArtUri
        FROM tracks t
        LEFT JOIN albums al ON al.id = t.album_id
        LEFT JOIN artists ar ON ar.id = t.artist_id
        WHERE t.genre_id = :genreId
        ORDER BY ar.sort_name, al.title, t.disc_no, t.track_no
        """
    )
    fun pagingByGenre(genreId: Long): PagingSource<Int, TrackListItem>

    /**
     * Instant global search. Resolves matching ids through the FTS index first,
     * then joins back for display fields — no full-table `LIKE` scan.
     */
    @Query(
        """
        SELECT t.id AS trackId, t.title AS title, t.duration_ms AS durationMs,
               t.is_lossless AS isLossless, t.codec AS codec,
               ar.name AS artistName, al.title AS albumTitle,
               al.art_uri AS albumArtUri
        FROM tracks t
        JOIN tracks_fts fts ON fts.rowid = t.id
        LEFT JOIN albums al ON al.id = t.album_id
        LEFT JOIN artists ar ON ar.id = t.artist_id
        WHERE tracks_fts MATCH :ftsQuery
        ORDER BY t.title_key ASC
        LIMIT 200
        """
    )
    suspend fun search(ftsQuery: String): List<TrackListItem>

    @Query("SELECT content_uri FROM tracks")
    suspend fun allContentUris(): List<String>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun count(): Int

    @Query("DELETE FROM tracks WHERE content_uri IN (:uris)")
    suspend fun deleteByUris(uris: List<String>)
}
