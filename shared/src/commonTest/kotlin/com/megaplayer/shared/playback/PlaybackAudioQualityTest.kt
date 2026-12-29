package com.megaplayer.shared.playback

import com.megaplayer.shared.settings.MobileAudioQuality
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackAudioQualityTest {
    @Test
    fun mobileQualityReplacesTheGeneralOneOnlyOnMeteredNetworks() {
        assertEquals("HIGH", audioQualitySettingFor("HIGH", MobileAudioQuality.LOW, metered = false))
        assertEquals("LOW", audioQualitySettingFor("HIGH", MobileAudioQuality.LOW, metered = true))
        assertEquals("HIGH", audioQualitySettingFor("HIGH", MobileAudioQuality.SAME, metered = true))
    }
}
