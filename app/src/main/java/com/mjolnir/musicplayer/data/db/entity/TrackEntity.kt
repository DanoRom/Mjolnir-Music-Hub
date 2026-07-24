package com.mjolnir.musicplayer.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * The central library row. Everything a 100k+ track collection needs to render
 * instantly lives here or is reachable in one indexed join.
 *
 * Scalability notes:
 *  - Denormalized [album_id]/[artist_id]/[genre_id] foreign keys keep list
 *    queries to a single indexed join and pair with Room `PagingSource`s so the
 *    UI only ever materializes the visible window.
 *  - [content_uri] + [date_modified] form the incremental-scan key: a re-scan
 *    only re-parses files whose modified time changed.
 *  - Searchable text is mirrored into an FTS4 table ([TrackFts]) rather than
 *    doing `LIKE '%...%'` scans over the base table.
 */
@Entity(
    tableName = "tracks",
    foreignKeys = [
        ForeignKey(entity = AlbumEntity::class, parentColumns = ["id"], childColumns = ["album_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ArtistEntity::class, parentColumns = ["id"], childColumns = ["artist_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = GenreEntity::class, parentColumns = ["id"], childColumns = ["genre_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [
        Index(value = ["content_uri"], unique = true),
        Index(value = ["album_id", "disc_no", "track_no"]),
        Index(value = ["artist_id"]),
        Index(value = ["genre_id"]),
        Index(value = ["title_key"]),
        Index(value = ["date_added"]),
    ],
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    // --- Identity / source ---
    val content_uri: String,          // MediaStore / SAF document URI
    val file_size: Long = 0,
    val date_added: Long = 0,
    val date_modified: Long = 0,      // incremental-scan key

    // --- Displayed metadata ---
    val title: String,
    val title_key: String,            // lowercased, article-stripped sort key
    val album_id: Long?,
    val artist_id: Long?,
    val genre_id: Long?,
    val track_no: Int = 0,
    val disc_no: Int = 1,
    val year: Int? = null,

    // --- Audiophile technical metadata ---
    val duration_ms: Long = 0,
    val bitrate_kbps: Int = 0,
    val sample_rate_hz: Int = 0,
    val bit_depth: Int = 0,           // 0 for lossy formats
    val channels: Int = 2,
    val codec: String? = null,        // FLAC, ALAC, MP3, AAC, DSD, ...
    val is_lossless: Boolean = false,

    // --- Playback state ---
    val play_count: Int = 0,
    val last_played: Long = 0,
    val rating: Int = 0,              // 0..5
    val replay_gain_db: Float = 0f,
)
