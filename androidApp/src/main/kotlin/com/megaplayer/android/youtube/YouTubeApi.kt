package com.megaplayer.android.youtube

import com.megaplayer.shared.state.GlobalYouTube
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.IOException

enum class YouTubeSearchFilter(
    val title: String,
    val params: String?,
) {
    Videos("YouTube", null),
    Channels("Каналы", "EgIQAg=="),
    Playlists("Плейлисты", "EgIQAw=="),
}

/** Ordinary YouTube through its web version. Nothing here uses the signed-in account. */
object YouTubeApi {
    private const val CHANNEL_VIDEOS = "EgZ2aWRlb3PyBgQKAjoA"
    private const val CHANNEL_PLAYLISTS = "EglwbGF5bGlzdHPyBgoKCEIGCgIQaCIA"

    private val innerTube get() = GlobalYouTube.innerTube

    suspend fun search(
        query: String,
        filter: YouTubeSearchFilter,
    ): YouTubePage =
        load(YouTubeParser::page) {
            innerTube.search(YouTubeClient.WEB, query = query, params = filter.params, setLogin = false)
        }

    suspend fun moreSearch(token: String): YouTubePage =
        load(YouTubeParser::page) {
            innerTube.search(YouTubeClient.WEB, continuation = token, setLogin = false)
        }

    suspend fun watch(videoId: String): YouTubeWatchPage =
        load(YouTubeParser::watch) {
            innerTube.next(YouTubeClient.WEB, videoId = videoId)
        }

    suspend fun moreRelated(token: String): YouTubePage =
        load(YouTubeParser::page) {
            innerTube.next(YouTubeClient.WEB, continuation = token)
        }

    suspend fun channel(channelId: String): YouTubeChannelPage =
        load({ YouTubeParser.channelPage(it, channelId) }) {
            innerTube.browse(YouTubeClient.WEB, browseId = channelId, params = CHANNEL_VIDEOS)
        }

    suspend fun channelPlaylists(channelId: String): YouTubePage =
        load({ root -> YouTubeParser.page(root["contents"]) }) {
            innerTube.browse(YouTubeClient.WEB, browseId = channelId, params = CHANNEL_PLAYLISTS)
        }.let { page -> page.copy(items = page.items.filterIsInstance<YouTubePlaylist>()) }

    suspend fun playlist(playlistId: String): YouTubePlaylistPage =
        load(YouTubeParser::playlistPage) {
            innerTube.browse(YouTubeClient.WEB, browseId = "VL$playlistId")
        }

    suspend fun moreBrowse(token: String): YouTubePage =
        load(YouTubeParser::page) {
            innerTube.browse(YouTubeClient.WEB, continuation = token)
        }

    private suspend fun <T> load(
        parse: (JsonObject) -> T,
        request: suspend () -> HttpResponse,
    ): T =
        withContext(Dispatchers.IO) {
            val response = request()
            if (!response.status.isSuccess()) throw IOException("YouTube: HTTP ${response.status.value}")
            parse(Json.parseToJsonElement(response.bodyAsText()).jsonObject)
        }
}
