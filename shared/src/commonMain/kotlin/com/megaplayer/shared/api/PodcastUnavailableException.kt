package com.megaplayer.shared.api

import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.podcast_unavailable_signed_out
import com.megaplayer.shared.generated.resources.unable_to_load_podcast
import org.jetbrains.compose.resources.StringResource

/** YouTube Music answered a podcast request without the podcast. */
class PodcastUnavailableException(
    val signedOut: Boolean,
) : Exception("Podcast response has no content signedOut=$signedOut")

val Throwable.podcastLoadErrorMessage: StringResource
    get() =
        if (this is PodcastUnavailableException && signedOut) {
            Res.string.podcast_unavailable_signed_out
        } else {
            Res.string.unable_to_load_podcast
        }
