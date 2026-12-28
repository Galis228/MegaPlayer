package com.megaplayer.android.youtube

import kotlinx.serialization.Serializable

/** An entry of a YouTube list: search results, a channel page or related videos. */
sealed interface YouTubeItem {
    val id: String
}

@Serializable
data class YouTubeVideo(
    override val id: String,
    val title: String,
    val channel: String = "",
    val channelId: String? = null,
    val channelAvatar: String? = null,
    val thumbnail: String? = null,
    val views: String = "",
    val age: String = "",
    val length: String = "",
    val isLive: Boolean = false,
) : YouTubeItem {
    /** "views · age" without empty parts. */
    val meta: String get() = listOf(views, age).filter(String::isNotBlank).joinToString(" · ")
}

data class YouTubeChannel(
    override val id: String,
    val name: String,
    val avatar: String? = null,
    val subscribers: String = "",
) : YouTubeItem

data class YouTubePlaylist(
    override val id: String,
    val title: String,
    val channel: String = "",
    val thumbnail: String? = null,
    val count: String = "",
) : YouTubeItem

data class YouTubePage(
    val items: List<YouTubeItem> = emptyList(),
    val continuation: String? = null,
)

data class YouTubeWatchPage(
    val title: String,
    val meta: String,
    val channel: YouTubeChannel?,
    val related: YouTubePage,
)

/** A sort order offered on a channel page; [token] loads its first page. */
data class YouTubeSort(
    val title: String,
    val token: String,
    val selected: Boolean,
)

data class YouTubeChannelPage(
    val channel: YouTubeChannel,
    val banner: String?,
    val videoCount: String,
    val sorts: List<YouTubeSort>,
    val videos: YouTubePage,
)

data class YouTubePlaylistPage(
    val title: String,
    val videos: YouTubePage,
)
