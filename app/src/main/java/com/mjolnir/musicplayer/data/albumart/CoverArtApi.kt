package com.mjolnir.musicplayer.data.albumart

import com.squareup.moshi.Json
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Minimal MusicBrainz + Cover Art Archive surface used by the art pipeline.
 *
 * Flow:
 *   1. Query MusicBrainz for a release-group matching artist + album.
 *   2. Take the release-group MBID.
 *   3. Fetch the front cover from the Cover Art Archive at
 *      `https://coverartarchive.org/release-group/{mbid}/front-500`.
 *
 * MusicBrainz asks callers to supply a descriptive User-Agent and to stay under
 * ~1 req/sec — both are enforced by the OkHttp interceptor in the network module.
 */
interface MusicBrainzApi {

    @GET("ws/2/release-group")
    suspend fun searchReleaseGroup(
        @Query("query") lucene: String,
        @Query("fmt") format: String = "json",
        @Query("limit") limit: Int = 1,
    ): ReleaseGroupSearchResponse
}

data class ReleaseGroupSearchResponse(
    @Json(name = "release-groups") val releaseGroups: List<ReleaseGroup> = emptyList(),
)

data class ReleaseGroup(
    @Json(name = "id") val mbid: String,
    @Json(name = "title") val title: String? = null,
    @Json(name = "primary-type") val primaryType: String? = null,
) {
    /** Cover Art Archive front-cover URL for this release group (500px). */
    fun frontCoverUrl(): String = "https://coverartarchive.org/release-group/$mbid/front-500"
}
