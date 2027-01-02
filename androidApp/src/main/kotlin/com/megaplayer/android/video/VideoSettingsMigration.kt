package com.megaplayer.android.video

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.megaplayer.android.youtube.qualityStep
import com.megaplayer.shared.settings.Settings

/** Moves what the video player used to keep in preferences of its own to [Settings], once. The saved value wins. */
internal object VideoSettingsMigration {
    fun run(
        context: Context,
        settings: Settings = Settings.shared,
    ) {
        with(context.getSharedPreferences("video_settings", Context.MODE_PRIVATE)) {
            move("background_play", { getBoolean(it, false) }) { settings.videoBackgroundPlay = it }
            move("auto_pip", { getBoolean(it, true) }) { settings.videoAutoPip = it }
            move("seek_step", { getInt(it, 10) }) { settings.videoSeekStepSeconds = it }
            move("library_sort", { getString(it, null) }) { saved -> saved?.let { settings.videoLibrarySort = it } }
        }
        with(context.getSharedPreferences("youtube_settings", Context.MODE_PRIVATE)) {
            move("sponsor_block", { getBoolean(it, true) }) { settings.youtubeSponsorBlock = it }
            // There was one quality for every network.
            move("max_height", { getInt(it, 0) }) {
                settings.videoQualityWifi = it
                settings.videoQualityMobile = it
            }
        }
        // The height of the picture itself used to be kept, such as 640 for a wide one.
        with(settings) {
            if (videoQualityWifi > 0) videoQualityWifi = qualityStep(videoQualityWifi)
            if (videoQualityMobile > 0) videoQualityMobile = qualityStep(videoQualityMobile)
        }
    }

    private fun <T> SharedPreferences.move(
        key: String,
        read: (String) -> T,
        write: (T) -> Unit,
    ) {
        if (!contains(key)) return
        write(read(key))
        edit { remove(key) }
    }
}
