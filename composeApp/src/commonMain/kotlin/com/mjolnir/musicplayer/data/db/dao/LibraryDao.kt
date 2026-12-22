package com.mjolnir.musicplayer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.mjolnir.musicplayer.data.db.entity.AlbumEntity
import com.mjolnir.musicplayer.data.db.entity.ArtistEntity
import com.mjolnir.musicplayer.data.db.entity.GenreEntity
import com.mjolnir.musicplayer.data.db.entity.PlaylistEntity
import com.mjolnir.musicplayer.data.db.entity.PlaylistTrackCrossRef
import com.mjolnir.musicplayer.data.db.entity.TrackEntity
import com.mjolnir.musicplayer.data.db.relation.AlbumRow
import com.mjolnir.musicplayer.data.db.relation.ArtistRow
import com.mjolnir.musicplayer.data.db.relation.GenreRow
import com.mjolnir.musicplayer.data.db.relation.KnownTrack
import com.mjolnir.musicplayer.data.db.relation.PlaylistRow
import com.mjolnir.musicplayer.data.db.relation.TrackListItem

private const val TRACK_COLUMNS = """
    SELECT t.id AS trackId, t.content_uri AS contentUri, t.title AS title,
           t.duration_ms AS durationMs, t.is_lossless AS isLossless, t.codec AS codec,
           ar.name AS artistName, al.title AS albumTitle, al.art_uri AS albumArtUri,
           t.album_id AS albumId, t.artist_id AS artistId
    FROM tracks t
    LEFT JOIN albums al ON al.id = t.album_id
    LEFT JOIN artists ar ON ar.id = t.artist_id
"""

/** All library reads and writes. Track lists are read in LIMIT/OFFSET pages. */
@Dao
interface LibraryDao {

    // ---- Track lists ----

    @Query("$TRACK_COLUMNS ORDER BY t.title_key, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracks(limit: Int, offset: Int): List<TrackListItem>

    @Query("$TRACK_COLUMNS ORDER BY ar.sort_name, al.title, t.disc_no, t.track_no, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracksByArtist(limit: Int, offset: Int): List<TrackListItem>

    @Query("$TRACK_COLUMNS ORDER BY t.date_added DESC, t.date_modified DESC, t.id DESC LIMIT :limit OFFSET :offset")
    suspend fun tracksByAdded(limit: Int, offset: Int): List<TrackListItem>

    @Query("$TRACK_COLUMNS ORDER BY t.play_count DESC, t.title_key, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracksByPlays(limit: Int, offset: Int): List<TrackListItem>

    @Query("$TRACK_COLUMNS ORDER BY t.duration_ms DESC, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracksByLength(limit: Int, offset: Int): List<TrackListItem>

    @Query("$TRACK_COLUMNS WHERE t.last_played > 0 ORDER BY t.last_played DESC, t.id LIMIT :limit OFFSET :offset")
    suspend fun recentlyPlayed(limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT COUNT(*) FROM tracks WHERE last_played > 0")
    suspend fun playedCount(): Int

    @Query("$TRACK_COLUMNS WHERE t.play_count > 0 ORDER BY t.play_count DESC, t.last_played DESC, t.id LIMIT :limit OFFSET :offset")
    suspend fun mostPlayed(limit: Int, offset: Int): List<TrackListItem>

    @Query("$TRACK_COLUMNS WHERE t.rating > 0 ORDER BY t.title_key, t.id LIMIT :limit OFFSET :offset")
    suspend fun favorites(limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT id FROM tracks WHERE rating > 0")
    suspend fun favoriteIds(): List<Long>

    @Query("$TRACK_COLUMNS WHERE t.id IN (:ids)")
    suspend fun tracksById(ids: List<Long>): List<TrackListItem>

    @Query("UPDATE tracks SET rating = :rating WHERE id = :id")
    suspend fun setRating(id: Long, rating: Int)

    @Query("UPDATE tracks SET play_count = play_count + 1, last_played = :time WHERE id = :id")
    suspend fun recordPlay(id: Long, time: Long)

    // ---- Playlists ----

    @Query(
        """
        SELECT p.id AS id, p.name AS name, COUNT(pt.track_id) AS trackCount,
               (SELECT al.art_uri FROM playlist_tracks x JOIN tracks t ON t.id = x.track_id
                JOIN albums al ON al.id = t.album_id
                WHERE x.playlist_id = p.id AND al.art_uri IS NOT NULL ORDER BY x.position LIMIT 1) AS artUri
        FROM playlists p LEFT JOIN playlist_tracks pt ON pt.playlist_id = p.id
        GROUP BY p.id
        ORDER BY p.name COLLATE NOCASE
        """
    )
    suspend fun playlists(): List<PlaylistRow>

    @Query("$TRACK_COLUMNS JOIN playlist_tracks pt ON pt.track_id = t.id WHERE pt.playlist_id = :id ORDER BY pt.position LIMIT :limit OFFSET :offset")
    suspend fun tracksOfPlaylist(id: Long, limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlist_id = :id")
    suspend fun playlistTrackCount(id: Long): Int

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("SELECT COALESCE(MAX(position), 0) FROM playlist_tracks WHERE playlist_id = :id")
    suspend fun lastPosition(id: Long): Double

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTracks(rows: List<PlaylistTrackCrossRef>): List<Long>

    @Query("DELETE FROM playlist_tracks WHERE playlist_id = :playlistId AND track_id = :trackId")
    suspend fun removeFromPlaylist(playlistId: Long, trackId: Long)

    /** Returns how many were new; a song is in a playlist at most once. */
    @Transaction
    suspend fun addToPlaylist(id: Long, trackIds: List<Long>): Int {
        val start = lastPosition(id)
        return insertPlaylistTracks(
            trackIds.mapIndexed { i, track -> PlaylistTrackCrossRef(id, track, start + i + 1) }
        ).count { it != -1L }
    }

    // ---- Counts ----

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun trackCount(): Int

    @Query("$TRACK_COLUMNS WHERE t.album_id = :id ORDER BY t.disc_no, t.track_no, t.title_key, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracksOfAlbum(id: Long, limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT COUNT(*) FROM tracks WHERE album_id = :id")
    suspend fun albumTrackCount(id: Long): Int

    @Query("$TRACK_COLUMNS WHERE t.artist_id = :id ORDER BY al.year, al.title, t.disc_no, t.track_no, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracksOfArtist(id: Long, limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT COUNT(*) FROM tracks WHERE artist_id = :id")
    suspend fun artistTrackCount(id: Long): Int

    @Query("$TRACK_COLUMNS WHERE t.genre_id = :id ORDER BY t.title_key, t.id LIMIT :limit OFFSET :offset")
    suspend fun tracksOfGenre(id: Long, limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT COUNT(*) FROM tracks WHERE genre_id = :id")
    suspend fun genreTrackCount(id: Long): Int

    /** [match] is an FTS expression, see `ftsQuery`. */
    @Query("$TRACK_COLUMNS WHERE t.id IN (SELECT rowid FROM tracks_fts WHERE tracks_fts MATCH :match) ORDER BY t.title_key, t.id LIMIT :limit OFFSET :offset")
    suspend fun search(match: String, limit: Int, offset: Int): List<TrackListItem>

    @Query("SELECT COUNT(*) FROM tracks_fts WHERE tracks_fts MATCH :match")
    suspend fun searchCount(match: String): Int

    @Query("$TRACK_COLUMNS WHERE t.id IN (SELECT id FROM tracks ORDER BY RANDOM() LIMIT :limit) ORDER BY RANDOM()")
    suspend fun randomTracks(limit: Int): List<TrackListItem>

    // ---- Browsing ----

    @Query(
        """
        SELECT al.id AS id, al.title AS title, ar.name AS artistName, al.year AS year,
               al.art_uri AS artUri, COUNT(t.id) AS trackCount
        FROM albums al
        JOIN artists ar ON ar.id = al.artist_id
        JOIN tracks t ON t.album_id = al.id
        GROUP BY al.id
        ORDER BY al.title COLLATE NOCASE
        """
    )
    suspend fun albums(): List<AlbumRow>

    @Query(
        """
        SELECT ar.id AS id, ar.name AS name, COUNT(t.id) AS trackCount
        FROM artists ar JOIN tracks t ON t.artist_id = ar.id
        GROUP BY ar.id
        ORDER BY ar.sort_name
        """
    )
    suspend fun artists(): List<ArtistRow>

    @Query(
        """
        SELECT g.id AS id, g.canonical_name AS name, COUNT(t.id) AS trackCount
        FROM genres g JOIN tracks t ON t.genre_id = g.id
        GROUP BY g.id
        ORDER BY g.sort_order
        """
    )
    suspend fun genres(): List<GenreRow>

    // ---- Indexing ----

    @Query("SELECT id, content_uri AS uri, date_modified AS modified, date_added AS added, play_count AS plays, last_played AS lastPlayed, rating FROM tracks")
    suspend fun knownTracks(): List<KnownTrack>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTracks(tracks: List<TrackEntity>): List<Long>

    @Update
    suspend fun updateTracks(tracks: List<TrackEntity>)

    /** One transaction per batch: far faster than one per row. */
    @Transaction
    suspend fun saveTracks(tracks: List<TrackEntity>) {
        insertTracks(tracks.filter { it.id == 0L })
        updateTracks(tracks.filter { it.id != 0L })
    }

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteTracks(ids: List<Long>)

    @Query("DELETE FROM albums WHERE id NOT IN (SELECT album_id FROM tracks WHERE album_id IS NOT NULL)")
    suspend fun deleteEmptyAlbums()

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGenre(genre: GenreEntity): Long

    @Query("SELECT id FROM genres WHERE canonical_name = :name")
    suspend fun genreId(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArtist(artist: ArtistEntity): Long

    @Query("SELECT id FROM artists WHERE name = :name")
    suspend fun artistId(name: String): Long?

    @Query("SELECT name FROM artists WHERE id = :id")
    suspend fun artistName(id: Long): String?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlbum(album: AlbumEntity): Long

    @Query("SELECT id FROM albums WHERE title = :title AND artist_id = :artistId")
    suspend fun albumId(title: String, artistId: Long): Long?

    // ---- Cover art ----

    @Query("SELECT * FROM albums WHERE art_state = 0 AND id > :afterId ORDER BY id LIMIT :limit")
    suspend fun albumsMissingArt(afterId: Long, limit: Int): List<AlbumEntity>

    @Query("UPDATE albums SET art_uri = :uri, art_state = :state WHERE id = :albumId")
    suspend fun setArt(albumId: Long, uri: String?, state: Int)
}
