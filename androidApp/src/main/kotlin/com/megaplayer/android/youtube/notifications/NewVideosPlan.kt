package com.megaplayer.android.youtube.notifications

import com.megaplayer.android.youtube.YouTubeNotification

/** What to show now and which entries of YouTube's list were dealt with. */
internal data class NewVideosPlan(
    val show: List<YouTubeNotification>,
    val known: List<String>,
)

/**
 * [known] is null when the list of this account was never looked at: what it holds then is old news and is only remembered.
 * Entries read on another device and those about comments are not shown.
 */
internal fun planNewVideos(
    loaded: List<YouTubeNotification>,
    known: List<String>?,
): NewVideosPlan {
    val before = known.orEmpty().toSet()
    val show =
        if (known == null) {
            emptyList()
        } else {
            loaded.filter { it.unread && it.videoId != null && !it.aboutComment && it.id !in before }.distinctBy { it.videoId }
        }
    return NewVideosPlan(show, (loaded.map { it.id } + known.orEmpty()).distinct().take(MAX_KNOWN))
}

/** The hours can go past midnight. The same hour at both ends means no quiet time. */
internal fun isQuietHour(
    hour: Int,
    start: Int,
    end: Int,
): Boolean = if (start <= end) hour in start until end else hour >= start || hour < end

private const val MAX_KNOWN = 300
