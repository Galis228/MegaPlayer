package com.megaplayer.android.youtube

import android.content.Context
import android.net.ConnectivityManager
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore

/** The picture quality wanted on Wi-Fi and on mobile data. Metered Wi-Fi, such as another phone's, counts as mobile data. */
internal object YouTubeQualityChoice {
    const val AUTO_MOBILE_MAX_HEIGHT = 720

    fun onMobile(context: Context): Boolean =
        PlaybackNetworkStateStore.current.isCellular ||
            context.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true

    /** The chosen quality; null picks one by the connection speed. */
    fun maxHeight(mobile: Boolean): Int? =
        (if (mobile) Settings.shared.videoQualityMobile else Settings.shared.videoQualityWifi).takeIf { it > 0 }

    /** Picked in the player: it holds for every network until the settings make them differ, then for the present one. */
    fun choose(
        mobile: Boolean,
        height: Int?,
    ) = with(Settings.shared) {
        val chosen = height ?: 0
        val same = videoQualityWifi == videoQualityMobile
        if (same || !mobile) videoQualityWifi = chosen
        if (same || mobile) videoQualityMobile = chosen
    }
}
