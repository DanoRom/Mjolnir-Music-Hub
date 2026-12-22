package com.mjolnir.musicplayer.data.albumart

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Looks albums up on MusicBrainz and loads covers from the Cover Art Archive. */
class MusicBrainzClient(private val http: HttpClient) {

    /** Cover image bytes, null if there is none. Throws if a service fails. */
    suspend fun findCover(artist: String, album: String): ByteArray? {
        val response = http.get("https://musicbrainz.org/ws/2/release-group") {
            parameter("query", "releasegroup:\"${escape(album)}\" AND artist:\"${escape(artist)}\"")
            parameter("fmt", "json")
            parameter("limit", 1)
            header("User-Agent", USER_AGENT)
        }
        check(response.status.isSuccess()) { "MusicBrainz answered ${response.status}" }
        val id = parseBestMatch(response.bodyAsText()) ?: return null

        val cover = http.get("https://coverartarchive.org/release-group/$id/front-500") {
            header("User-Agent", USER_AGENT)
        }
        if (cover.status == HttpStatusCode.NotFound) return null
        check(cover.status.isSuccess()) { "Cover Art Archive answered ${cover.status}" }
        return cover.body<ByteArray>()
    }

    companion object {
        private const val USER_AGENT =
            "MjolnirMusicPlayer/1.0.0 ( https://github.com/danorom/mj-lnir_music-player )"
        private const val MIN_SCORE = 85
        private val json = Json { ignoreUnknownKeys = true }

        private fun escape(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")

        /** Id of the first match, unless it is too uncertain to be the same album. */
        internal fun parseBestMatch(body: String): String? =
            json.decodeFromString(ReleaseGroupSearch.serializer(), body)
                .releaseGroups.firstOrNull()?.takeIf { it.score >= MIN_SCORE }?.id
    }
}

@Serializable
internal data class ReleaseGroupSearch(
    @SerialName("release-groups") val releaseGroups: List<ReleaseGroup> = emptyList(),
)

@Serializable
internal data class ReleaseGroup(val id: String, val score: Int = 0)
