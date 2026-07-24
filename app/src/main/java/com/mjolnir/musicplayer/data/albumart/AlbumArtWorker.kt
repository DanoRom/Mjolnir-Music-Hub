package com.mjolnir.musicplayer.data.albumart

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.mjolnir.musicplayer.data.db.MjolnirDatabase
import com.mjolnir.musicplayer.data.db.entity.ArtState
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

/**
 * Background worker that fills in missing album art.
 *
 * Runs off the UI thread under WorkManager constraints (network-connected,
 * battery-not-low). Each pass takes a bounded batch of albums still in
 * [ArtState.MISSING], resolves a cover via MusicBrainz + the Cover Art Archive,
 * downloads it to the app's private art cache, and records the local URI.
 *
 * Politeness: MusicBrainz requests are spaced ~1s apart. Albums with no match
 * are marked [ArtState.UNAVAILABLE] so they are never retried on the next scan.
 */
@HiltWorker
class AlbumArtWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val db: MjolnirDatabase,
    private val api: MusicBrainzApi,
    private val cache: ArtCache,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val albums = db.albumDao().albumsMissingArt(BATCH)
        if (albums.isEmpty()) return Result.success()

        for (album in albums) {
            try {
                val artist = db.artistDao().nameById(album.artist_id) ?: continue
                val lucene = "releasegroup:\"${album.title}\" AND artist:\"$artist\""
                val match = api.searchReleaseGroup(lucene).releaseGroups.firstOrNull()

                if (match == null) {
                    db.albumDao().setArt(album.id, uri = null, state = ArtState.UNAVAILABLE)
                } else {
                    val localUri = cache.download(match.frontCoverUrl(), album.id)
                    if (localUri != null) {
                        db.albumDao().setArt(album.id, uri = localUri, state = ArtState.FETCHED)
                    } else {
                        db.albumDao().setArt(album.id, uri = null, state = ArtState.UNAVAILABLE)
                    }
                }
            } catch (e: Exception) {
                // Transient failure: leave MISSING so the next run retries.
            }
            delay(MUSICBRAINZ_THROTTLE_MS)   // stay within MusicBrainz rate limits
        }

        // More albums may remain; re-enqueue by reporting retry.
        return if (db.albumDao().albumsMissingArt(1).isNotEmpty()) Result.retry() else Result.success()
    }

    companion object {
        const val WORK_NAME = "album_art_fetch"
        private const val BATCH = 25
        private const val MUSICBRAINZ_THROTTLE_MS = 1_100L
    }
}
