package com.mjolnir.musicplayer.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.mjolnir.musicplayer.data.db.dao.AlbumDao
import com.mjolnir.musicplayer.data.db.dao.ArtistDao
import com.mjolnir.musicplayer.data.db.dao.EqPresetDao
import com.mjolnir.musicplayer.data.db.dao.GenreDao
import com.mjolnir.musicplayer.data.db.dao.TrackDao
import com.mjolnir.musicplayer.data.db.entity.AlbumEntity
import com.mjolnir.musicplayer.data.db.entity.ArtistEntity
import com.mjolnir.musicplayer.data.db.entity.EqPresetEntity
import com.mjolnir.musicplayer.data.db.entity.GenreEntity
import com.mjolnir.musicplayer.data.db.entity.PlaylistEntity
import com.mjolnir.musicplayer.data.db.entity.PlaylistTrackCrossRef
import com.mjolnir.musicplayer.data.db.entity.TrackEntity
import com.mjolnir.musicplayer.data.db.entity.TrackFts

/**
 * Room database for the Mjölnir library index.
 *
 * WAL journaling (Room's default from 2.x) plus the FTS mirror and the narrow
 * paged projections are what let the catalog scale to 100k+ tracks with a
 * responsive UI.
 */
@Database(
    entities = [
        TrackEntity::class,
        TrackFts::class,
        AlbumEntity::class,
        ArtistEntity::class,
        GenreEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        EqPresetEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class MjolnirDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun albumDao(): AlbumDao
    abstract fun artistDao(): ArtistDao
    abstract fun genreDao(): GenreDao
    abstract fun eqPresetDao(): EqPresetDao

    companion object {
        const val NAME = "mjolnir.db"
    }
}
