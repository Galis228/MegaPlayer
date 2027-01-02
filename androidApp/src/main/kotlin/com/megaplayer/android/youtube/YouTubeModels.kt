package com.megaplayer.android.youtube

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** An entry of a YouTube list: search results, a channel page or related videos. */
@Serializable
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
    /** Only paying members of the channel can watch it. */
    val sponsorsOnly: Boolean = false,
    /** How much of it the account has watched, in percent. */
    @Transient val watched: Int? = null,
    /** Tells YouTube "not interested"; only lists of the account have it. */
    @Transient val dismissToken: String? = null,
) : YouTubeItem {
    /** "views · age" without empty parts. */
    val meta: String get() = listOf(views, age).filter(String::isNotBlank).joinToString(" · ")
}

@Serializable
data class YouTubeChannel(
    override val id: String,
    val name: String,
    val avatar: String? = null,
    val subscribers: String = "",
    val hasNew: Boolean = false,
    val subscribed: Boolean = false,
    /** Only pages loaded for a signed-in account have it. */
    @Transient val bell: YouTubeBell? = null,
) : YouTubeItem

/** What the bell next to the subscription tells about. */
enum class YouTubeBellLevel(
    val title: String,
    val description: String,
) {
    All("Все", "О каждом новом видео"),
    Personalized("По рекомендациям", "О том, что YouTube выберет для вас"),
    Off("Выключены", "Уведомлений от канала не будет"),
}

/** [current] is null when YouTube did not say it; [commands] are what it wants to be sent for each choice. */
data class YouTubeBell(
    val current: YouTubeBellLevel?,
    val commands: Map<YouTubeBellLevel, String>,
)

/** A vertical video of the Shorts section. */
@Serializable
data class YouTubeShort(
    override val id: String,
    val title: String = "",
    val views: String = "",
    val thumbnail: String? = null,
    val sponsorsOnly: Boolean = false,
) : YouTubeItem

@Serializable
data class YouTubePlaylist(
    override val id: String,
    val title: String,
    val channel: String = "",
    val thumbnail: String? = null,
    val count: String = "",
) : YouTubeItem

/** A post of a channel: a text with pictures, a video or a poll. */
@Serializable
data class YouTubePost(
    override val id: String,
    val author: String,
    val avatar: String? = null,
    val text: String = "",
    val age: String = "",
    val likes: String = "",
    val comments: String = "",
    val images: List<String> = emptyList(),
    val video: YouTubeVideo? = null,
    val choices: List<String> = emptyList(),
    val votes: String = "",
    @Transient val links: List<YouTubeLink> = emptyList(),
) : YouTubeItem

/** The video that introduces a channel on its first page. */
@Serializable
data class YouTubeTrailer(
    val video: YouTubeVideo,
    val description: String = "",
) : YouTubeItem {
    override val id: String get() = video.id
}

/** A titled row on the first page of a channel. It leads to [playlistId] or [tab], when there is more than fits in it. */
@Serializable
data class YouTubeShelf(
    override val id: String,
    val title: String,
    val items: List<YouTubeItem>,
    val playlistId: String? = null,
    val tab: YouTubeChannelTab? = null,
) : YouTubeItem

@Serializable
data class YouTubePage(
    val items: List<YouTubeItem> = emptyList(),
    val continuation: String? = null,
    val shorts: List<YouTubeShort> = emptyList(),
)

/** A topic offered above the recommendations; [token] loads them. */
data class YouTubeTopic(
    val title: String,
    val token: String,
)

enum class YouTubeRating { None, Like, Dislike }

data class YouTubeWatchPage(
    val title: String,
    val meta: String,
    val channel: YouTubeChannel?,
    val related: YouTubePage,
    val rating: YouTubeRating = YouTubeRating.None,
    val likes: String = "",
    val commentsToken: String? = null,
    val commentCount: String = "",
    val description: YouTubeDescription = YouTubeDescription(),
    val chapters: List<YouTubeChapter> = emptyList(),
)

/** The author's text under a video, with the exact numbers that the page itself shortens. */
data class YouTubeDescription(
    val text: String = "",
    val links: List<YouTubeLink> = emptyList(),
    val views: String = "",
    val date: String = "",
)

/** A part of a text that opens [target]. */
data class YouTubeLink(
    val start: Int,
    val end: Int,
    val target: YouTubeLinkTarget,
)

sealed interface YouTubeLinkTarget {
    data class Web(
        val url: String,
    ) : YouTubeLinkTarget

    /** A place in the same video. */
    data class Moment(
        val positionMs: Long,
    ) : YouTubeLinkTarget

    data class Video(
        val id: String,
    ) : YouTubeLinkTarget

    data class Channel(
        val id: String,
    ) : YouTubeLinkTarget
}

data class YouTubeShortDetails(
    val title: String,
    val channel: YouTubeChannel?,
    val likes: String,
    val comments: String,
    val rating: YouTubeRating,
    val commentsToken: String? = null,
)

data class YouTubeShortsPage(
    val shorts: List<YouTubeShort>,
    val continuation: String?,
)

data class YouTubeComment(
    val id: String,
    val author: String,
    val avatar: String?,
    val channelId: String?,
    val text: String,
    val age: String,
    val likes: String,
    val liked: Boolean,
    val replyCount: String,
    val repliesToken: String? = null,
    val likeAction: String? = null,
    val unlikeAction: String? = null,
    val replyParams: String? = null,
)

data class YouTubeCommentsPage(
    val comments: List<YouTubeComment>,
    val continuation: String?,
    val count: String = "",
)

data class YouTubeNotification(
    val id: String,
    val text: String,
    val age: String,
    val avatar: String?,
    val thumbnail: String?,
    val videoId: String?,
    val unread: Boolean,
    val aboutComment: Boolean = false,
)

/** One of the account's playlists, offered when saving a video. */
data class YouTubeSaveTarget(
    val id: String,
    val title: String,
    val contains: Boolean,
)

/** A sort order offered on a channel page; [token] loads its first page. */
data class YouTubeSort(
    val title: String,
    val token: String,
    val selected: Boolean,
)

/** [key] is the name YouTube itself uses for the tab in addresses, the same in every language. */
enum class YouTubeChannelTab(
    val title: String,
    val key: String,
) {
    Home("Главная", "featured"),
    Videos("Видео", "videos"),
    Shorts("Shorts", "shorts"),
    Streams("Трансляции", "streams"),
    Playlists("Плейлисты", "playlists"),
    Posts("Записи", "posts"),
}

data class YouTubeChannelPage(
    val channel: YouTubeChannel,
    val banner: String?,
    val videoCount: String,
    val sorts: List<YouTubeSort>,
    val videos: YouTubePage,
    val handle: String = "",
    val verified: Boolean = false,
    val description: String = "",
    /** The first link of the channel and how many more there are. */
    val links: String = "",
    /** Loads [YouTubeChannelAbout]. */
    val aboutToken: String? = null,
    /** The tabs this channel has, each with what opens it. */
    val tabs: Map<YouTubeChannelTab, String> = emptyMap(),
    /** The tab the page came with. */
    val selected: YouTubeChannelTab? = null,
)

data class YouTubeChannelAbout(
    val description: String = "",
    val links: List<YouTubeChannelLink> = emptyList(),
    val joined: String = "",
    val country: String = "",
    val views: String = "",
    val subscribers: String = "",
    val videoCount: String = "",
    val address: String = "",
)

data class YouTubeChannelLink(
    val title: String,
    /** The address as people read it. */
    val label: String,
    val url: String,
)

data class YouTubePlaylistPage(
    val title: String,
    val videos: YouTubePage,
)
