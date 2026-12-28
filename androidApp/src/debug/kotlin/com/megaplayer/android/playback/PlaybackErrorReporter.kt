package com.megaplayer.android.playback

import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.playback.PlaybackErrorContext
import com.megaplayer.shared.youtube.playback.PlaybackResource

internal object PlaybackErrorReporter {
    fun setActivePlayback(
        song: SongItem,
        resource: PlaybackResource?,
    ) = Unit

    fun clearActivePlayback() = Unit

    fun report(
        error: Throwable,
        context: PlaybackErrorContext,
    ) = Unit
}
