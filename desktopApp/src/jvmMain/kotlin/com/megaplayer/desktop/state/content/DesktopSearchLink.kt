package com.megaplayer.desktop.state.content

import com.megaplayer.shared.utils.parseYouTubePodcastId
import com.megaplayer.shared.utils.parseYouTubeUrl
import com.metrolist.innertubex.utils.YouTubeUrlParser

internal sealed interface DesktopSearchLink {
    data class Podcast(
        val id: String,
    ) : DesktopSearchLink

    data class Media(
        val destination: YouTubeUrlParser.ParsedUrl,
    ) : DesktopSearchLink
}

internal fun resolveDesktopSearchLink(query: String): DesktopSearchLink? =
    parseYouTubePodcastId(query)?.let(DesktopSearchLink::Podcast)
        ?: parseYouTubeUrl(query)?.let(DesktopSearchLink::Media)
