package com.mjolnir.musicplayer.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mjolnir.musicplayer.data.db.entity.AlbumEntity
import com.mjolnir.musicplayer.data.db.entity.ArtistEntity
import com.mjolnir.musicplayer.data.db.entity.GenreEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GenreDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(genre: GenreEntity): Long

    @Query("SELECT id FROM genres WHERE canonical_name = :name LIMIT 1")
    suspend fun findId(name: String): Long?

    @Query("SELECT * FROM genres ORDER BY sort_order, canonical_name")
    fun observeAll(): Flow<List<GenreEntity>>
}

@Dao
interface ArtistDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(artist: ArtistEntity): Long

    @Query("SELECT id FROM artists WHERE name = :name LIMIT 1")
    suspend fun findId(name: String): Long?

    @Query("SELECT name FROM artists WHERE id = :id LIMIT 1")
    suspend fun nameById(id: Long): String?
}

@Dao
interface AlbumDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(album: AlbumEntity): Long

    @Query("SELECT id FROM albums WHERE title = :title AND artist_id = :artistId LIMIT 1")
    suspend fun findId(title: String, artistId: Long): Long?

    /** Feeds the album-art worker: only albums still missing artwork. */
    @Query("SELECT * FROM albums WHERE art_state = 0 LIMIT :limit")
    suspend fun albumsMissingArt(limit: Int): List<AlbumEntity>

    @Query("UPDATE albums SET art_uri = :uri, art_state = :state WHERE id = :albumId")
    suspend fun setArt(albumId: Long, uri: String?, state: Int)
}
