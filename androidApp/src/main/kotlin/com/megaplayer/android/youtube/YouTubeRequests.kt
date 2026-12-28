package com.megaplayer.android.youtube

import com.megaplayer.shared.state.GlobalYouTube
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.Context
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.security.MessageDigest

/** Requests to the web version of YouTube that the library has no method for, signed with the account when there is one. */
internal object YouTubeRequests {
    private const val ORIGIN = "https://www.youtube.com"
    private val json = Json { explicitNulls = false }

    suspend fun post(
        endpoint: String,
        body: JsonObjectBuilder.() -> Unit,
    ): HttpResponse {
        val session = GlobalYouTube.innerTube.sessionSnapshot()
        val client = YouTubeClient.WEB
        val context = client.toContext(session.locale, session.visitorData, session.dataSyncId)
        val payload =
            buildJsonObject {
                put("context", json.encodeToJsonElement(Context.serializer(), context))
                body()
            }
        return GlobalYouTube.client.post("$ORIGIN/youtubei/v1/$endpoint?prettyPrint=false") {
            header("X-YouTube-Client-Name", client.clientId)
            header("X-YouTube-Client-Version", client.clientVersion)
            header("Origin", ORIGIN)
            header("X-Origin", ORIGIN)
            header("Referer", "$ORIGIN/")
            header(HttpHeaders.UserAgent, client.userAgent)
            session.visitorData?.let { header("X-Goog-Visitor-Id", it) }
            accountHeaders(session, System.currentTimeMillis() / 1000).forEach { (name, value) -> header(name, value) }
            setBody(TextContent(payload.toString(), ContentType.Application.Json))
        }
    }

    internal fun accountHeaders(
        session: InnerTube.SessionSnapshot,
        nowSeconds: Long,
    ): Map<String, String> {
        val cookie = session.cookie?.takeIf(String::isNotBlank) ?: return emptyMap()
        val sapisid = session.sapisid?.takeIf(String::isNotBlank) ?: return emptyMap()
        val hash =
            MessageDigest
                .getInstance("SHA-1")
                .digest("$nowSeconds $sapisid $ORIGIN".encodeToByteArray())
                .joinToString("") { "%02x".format(it) }
        return buildMap {
            put(HttpHeaders.Cookie, cookie)
            put(HttpHeaders.Authorization, "SAPISIDHASH ${nowSeconds}_$hash")
            put("X-Goog-AuthUser", session.authUser)
            session.delegatedSessionId?.let { put("X-Goog-PageId", it) }
        }
    }

    suspend fun removeFromPlaylist(
        playlistId: String,
        videoId: String,
    ): HttpResponse =
        post("browse/edit_playlist") {
            put("playlistId", playlistId)
            putJsonArray("actions") {
                addJsonObject {
                    put("action", "ACTION_REMOVE_VIDEO_BY_VIDEO_ID")
                    put("removedVideoId", videoId)
                }
            }
        }

    suspend fun saveTargets(videoId: String): HttpResponse =
        post("playlist/get_add_to_playlist") {
            putJsonArray("videoIds") { add(videoId) }
            put("excludeWatchLater", false)
        }

    /** Without a video YouTube itself chooses what the feed starts with. */
    suspend fun short(videoId: String?): HttpResponse =
        post("reel/reel_item_watch") {
            putJsonObject("playerRequest") { videoId?.let { put("videoId", it) } }
            if (videoId == null) {
                put("inputType", "REEL_WATCH_INPUT_TYPE_SEEDLESS")
                put("params", "CA8%3D")
            }
            put("disablePlayerResponse", true)
        }
}
