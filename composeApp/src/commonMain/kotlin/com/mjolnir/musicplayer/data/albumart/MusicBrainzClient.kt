package com.mjolnir.musicplayer.data.albumart

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.call.body
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Shared MusicBrainz + Cover Art Archive client. The HTTP engine is provided per
 * platform (OkHttp on Android, CIO on desktop) but the request/response logic
 * lives here once.
 *
 * Flow: search a release-group by artist + album → take its MBID → the Cover Art
 * Archive front-cover URL is derived from that MBID.
 *
 * MusicBrainz asks callers for a descriptive User-Agent and ~1 req/sec; both are
 * honored here and by the scheduling caller.
 */
class MusicBrainzClient(private val http: HttpClient) {

    suspend fun findFrontCoverUrl(artist: String, album: String): String? {
        val lucene = "releasegroup:\"$album\" AND artist:\"$artist\""
        val response: ReleaseGroupSearch = http.get("$BASE/ws/2/release-group") {
            parameter("query", lucene)
            parameter("fmt", "json")
            parameter("limit", 1)
            header("User-Agent", USER_AGENT)
        }.body()

        val mbid = response.releaseGroups.firstOrNull()?.mbid ?: return null
        return "https://coverartarchive.org/release-group/$mbid/front-500"
    }

    companion object {
        private const val BASE = "https://musicbrainz.org"
        private const val USER_AGENT =
            "MjolnirMusicPlayer/1.0.0 ( https://github.com/danorom/mj-lnir_music-player )"
    }
}

@Serializable
data class ReleaseGroupSearch(
    @SerialName("release-groups") val releaseGroups: List<ReleaseGroup> = emptyList(),
)

@Serializable
data class ReleaseGroup(
    @SerialName("id") val mbid: String,
    @SerialName("title") val title: String? = null,
    @SerialName("primary-type") val primaryType: String? = null,
)
