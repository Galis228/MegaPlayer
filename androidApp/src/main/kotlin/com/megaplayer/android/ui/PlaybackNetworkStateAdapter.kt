package com.megaplayer.android.ui

import com.megaplayer.shared.youtube.playback.PlaybackNetworkState
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore

object PlaybackNetworkStateAdapter {
    @Volatile
    var latest: PlaybackNetworkState = PlaybackNetworkState(scope = "", connected = true)
        private set

    fun publish(
        scope: String,
        connected: Boolean,
        isCellular: Boolean = false,
        isMetered: Boolean = false,
    ) {
        latest = PlaybackNetworkState(scope = scope, connected = connected, isCellular = isCellular, isMetered = isMetered)
        PlaybackNetworkStateStore.publish(latest)
    }
}
