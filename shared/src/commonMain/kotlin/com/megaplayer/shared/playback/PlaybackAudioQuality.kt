package com.megaplayer.shared.playback

import com.megaplayer.shared.settings.MobileAudioQuality
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.innertubex.extraction.AudioQuality

/** The quality stored as [setting], or automatic when the stored name is unknown. */
fun audioQualityOf(setting: String): AudioQuality = AudioQuality.entries.firstOrNull { it.name == setting } ?: AudioQuality.AUTO

fun playbackAudioQuality(): AudioQuality = audioQualityOf(playbackAudioQualitySetting())

/** The quality chosen for the network in use now. */
fun playbackAudioQualitySetting(): String =
    audioQualitySettingFor(
        setting = Settings.shared.audioQuality,
        mobile = Settings.shared.audioQualityMobile,
        metered = PlaybackNetworkStateStore.current.isMetered,
    )

internal fun audioQualitySettingFor(
    setting: String,
    mobile: MobileAudioQuality,
    metered: Boolean,
): String = if (metered && mobile != MobileAudioQuality.SAME) mobile.name else setting
