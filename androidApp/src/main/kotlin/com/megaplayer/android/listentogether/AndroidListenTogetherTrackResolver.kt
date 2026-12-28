package com.megaplayer.android.listentogether

import com.megaplayer.shared.listentogether.ListenTogetherTrackResolver
import com.megaplayer.shared.listentogether.toSongItem
import com.megaplayer.shared.model.SongItem

internal fun androidListenTogetherTrackResolver(
    metadata: suspend (String) -> SongItem?,
    fallbackArtist: suspend () -> String,
): ListenTogetherTrackResolver =
    ListenTogetherTrackResolver { track ->
        metadata(track.id) ?: track.toSongItem(
            fallbackArtist = fallbackArtist(),
            omitNonPositiveDuration = true,
        )
    }
