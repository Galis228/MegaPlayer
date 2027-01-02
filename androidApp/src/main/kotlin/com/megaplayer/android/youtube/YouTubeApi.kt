package com.megaplayer.android.youtube

import com.megaplayer.shared.state.GlobalYouTube
import com.metrolist.innertubex.InnerTubeHttpException
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.io.IOException

enum class YouTubeSearchFilter(
    val title: String,
    val params: String?,
) {
    Videos("Все", null),
    Channels("Каналы", "EgIQAg=="),
    Playlists("Плейлисты", "EgIQAw=="),
}

/** YouTube wants the account to sign in again. */
class YouTubeSignedOutException : IOException("YouTube: signed out")

/** Ordinary YouTube through its web version. Pages come for the signed-in account when there is one; searches do not. */
object YouTubeApi {
    private const val CHANNEL_VIDEOS = "EgZ2aWRlb3PyBgQKAjoA"
    private const val CHANNEL_SHORTS = "EgZzaG9ydHPyBgUKA5oBAA=="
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

    internal suspend fun captionTracks(
        videoId: String,
        client: YouTubeClient,
    ): List<YouTubeCaptionTrack> = load(YouTubeCaptions::parseTracks) { innerTube.player(client, videoId) }

    internal suspend fun soundTracks(
        videoId: String,
        client: YouTubeClient,
    ): YouTubeSoundTracks = load(YouTubeAudioTracks::parseAnswer) { innerTube.player(client, videoId) }

    suspend fun isForSponsorsOnly(videoId: String): Boolean =
        load(YouTubeParser::refusedForSponsors) { innerTube.player(YouTubeClient.WEB, videoId) }

    suspend fun moreRelated(token: String): YouTubePage =
        load(YouTubeParser::page) {
            innerTube.next(YouTubeClient.WEB, continuation = token)
        }

    suspend fun channel(channelId: String): YouTubeChannelPage =
        load({ YouTubeParser.channelPage(it, channelId) }) {
            innerTube.browse(YouTubeClient.WEB, browseId = channelId, params = CHANNEL_VIDEOS)
        }

    /** The page a channel opens with, and the list of the tab it opens on. Without tabs in the answer it is the list of videos. */
    suspend fun channelStart(channelId: String): Pair<YouTubeChannelPage, YouTubePage> {
        val (page, first) =
            load({ root ->
                val page = YouTubeParser.channelPage(root, channelId)
                page to page.selected?.let { tabPage(it, root["contents"], page.channel) }
            }) {
                innerTube.browse(YouTubeClient.WEB, browseId = channelId)
            }
        if (first != null && page.selected in page.tabs) return page to first
        val videos = channel(channelId)
        val tabs =
            page.tabs.ifEmpty {
                mapOf(
                    YouTubeChannelTab.Videos to CHANNEL_VIDEOS,
                    YouTubeChannelTab.Shorts to CHANNEL_SHORTS,
                    YouTubeChannelTab.Playlists to CHANNEL_PLAYLISTS,
                )
            }
        return videos.copy(tabs = mapOf(YouTubeChannelTab.Videos to CHANNEL_VIDEOS) + tabs, selected = YouTubeChannelTab.Videos) to
            videos.videos
    }

    /** The orders offered on a tab and its list. */
    suspend fun channelTab(
        channel: YouTubeChannel,
        tab: YouTubeChannelTab,
        params: String,
    ): Pair<List<YouTubeSort>, YouTubePage> =
        load({ root -> YouTubeParser.sorts(root) to tabPage(tab, root["contents"], channel) }) {
            innerTube.browse(YouTubeClient.WEB, browseId = channel.id, params = params)
        }

    /** The next page of a tab, or its list in another order. */
    suspend fun moreOfChannel(
        channel: YouTubeChannel,
        tab: YouTubeChannelTab,
        token: String,
    ): YouTubePage =
        load({ root -> tabPage(tab, root, channel) }) {
            innerTube.browse(YouTubeClient.WEB, continuation = token)
        }

    suspend fun channelAbout(token: String): YouTubeChannelAbout =
        load(YouTubeParser::channelAbout) {
            innerTube.browse(YouTubeClient.WEB, continuation = token)
        }

    private fun tabPage(
        tab: YouTubeChannelTab,
        root: JsonElement?,
        channel: YouTubeChannel,
    ): YouTubePage =
        when (tab) {
            YouTubeChannelTab.Home -> {
                YouTubeParser.channelItems(root, channel)
            }

            YouTubeChannelTab.Posts -> {
                YouTubeParser.channelItems(root, channel).let { page -> page.copy(items = page.items.filterIsInstance<YouTubePost>()) }
            }

            YouTubeChannelTab.Videos, YouTubeChannelTab.Streams -> {
                YouTubeParser.page(root).withChannel(channel)
            }

            YouTubeChannelTab.Shorts -> {
                YouTubeParser.page(root).shortsOnly()
            }

            YouTubeChannelTab.Playlists -> {
                YouTubeParser.page(root).let { page -> page.copy(items = page.items.filterIsInstance<YouTubePlaylist>()) }
            }
        }

    suspend fun playlist(playlistId: String): YouTubePlaylistPage =
        load(YouTubeParser::playlistPage) {
            innerTube.browse(YouTubeClient.WEB, browseId = "VL$playlistId")
        }

    suspend fun moreBrowse(token: String): YouTubePage =
        load(YouTubeParser::page) {
            innerTube.browse(YouTubeClient.WEB, continuation = token)
        }

    /** The recommendations and the topics offered above them. */
    suspend fun home(): Pair<YouTubePage, List<YouTubeTopic>> =
        load({ YouTubeParser.page(it) to YouTubeParser.topics(it) }, account = true) { browse("FEwhat_to_watch") }

    suspend fun subscriptionVideos(): YouTubePage = load(YouTubeParser::page, account = true) { browse("FEsubscriptions") }

    suspend fun subscriptions(): List<YouTubeChannel> =
        load(YouTubeParser::subscriptions, account = true) { YouTubeRequests.post("guide") {} }.ifEmpty {
            val page = load(YouTubeParser::page, account = true) { browse("FEchannels") }
            page.items.filterIsInstance<YouTubeChannel>().map { it.copy(subscribed = true) }
        }

    suspend fun history(): YouTubePage = load(YouTubeParser::page, account = true) { browse("FEhistory") }

    suspend fun playlists(): YouTubePage =
        load(YouTubeParser::page, account = true) { browse("FEplaylist_aggregation") }
            .let { page -> page.copy(items = page.items.filterIsInstance<YouTubePlaylist>()) }

    suspend fun shorts(continuation: String?): YouTubeShortsPage =
        load(YouTubeParser::shorts) {
            if (continuation == null) {
                YouTubeRequests.short(null)
            } else {
                YouTubeRequests.post("reel/reel_watch_sequence") { put("sequenceParams", continuation) }
            }
        }

    suspend fun shortDetails(videoId: String): YouTubeShortDetails = load(YouTubeParser::shortDetails) { YouTubeRequests.short(videoId) }

    /**
     * [token] comes from the watch page, the previous page or a comment with replies.
     * Comments of [shorts] are served from another address.
     */
    suspend fun comments(
        token: String,
        shorts: Boolean = false,
    ): YouTubeCommentsPage =
        load(YouTubeParser::comments) {
            if (shorts) {
                innerTube.browse(YouTubeClient.WEB, continuation = token)
            } else {
                innerTube.next(YouTubeClient.WEB, continuation = token)
            }
        }

    suspend fun notifications(): List<YouTubeNotification> =
        load(YouTubeParser::notifications, account = true) {
            YouTubeRequests.post("notification/get_notification_menu") {
                put("notificationsMenuRequestType", "NOTIFICATIONS_MENU_REQUEST_TYPE_INBOX")
            }
        }

    suspend fun unseenNotifications(): Int =
        load(YouTubeParser::unseenNotifications, account = true) { YouTubeRequests.post("notification/get_unseen_count") {} }

    suspend fun saveTargets(videoId: String): List<YouTubeSaveTarget> =
        load(YouTubeParser::saveTargets, account = true) { YouTubeRequests.saveTargets(videoId) }

    private fun YouTubePage.shortsOnly() = copy(items = shorts, shorts = emptyList())

    private suspend fun browse(id: String) = innerTube.browse(YouTubeClient.WEB, browseId = id, setLogin = true)

    /** The saved login is read in the background when the app starts, a moment after the first screen asks for its list. */
    private suspend fun awaitSession() {
        if (!YouTubeAccount.isSignedIn) return
        withTimeoutOrNull(5_000) { while (!innerTube.hasSapCookieAuth()) delay(50) }
    }

    private suspend fun <T> load(
        parse: (JsonObject) -> T,
        account: Boolean = false,
        request: suspend () -> HttpResponse,
    ): T =
        withContext(Dispatchers.IO) {
            awaitSession()
            val response =
                try {
                    request()
                } catch (error: InnerTubeHttpException) {
                    if (account && error.status == HttpStatusCode.Unauthorized) throw YouTubeSignedOutException()
                    throw error
                }
            if (account && response.status == HttpStatusCode.Unauthorized) throw YouTubeSignedOutException()
            if (!response.status.isSuccess()) throw IOException("YouTube: HTTP ${response.status.value}")
            val root = Json.parseToJsonElement(response.bodyAsText()).jsonObject
            if (account && YouTubeParser.isSignedOut(root)) throw YouTubeSignedOutException()
            parse(root)
        }
}
