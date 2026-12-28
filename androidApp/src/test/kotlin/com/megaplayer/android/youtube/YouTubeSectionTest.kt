package com.megaplayer.android.youtube

import android.content.Context
import androidx.core.content.edit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class YouTubeSectionTest {
    private val context = RuntimeEnvironment.getApplication()
    private val prefs = context.getSharedPreferences("youtube_settings", Context.MODE_PRIVATE)

    /** The section is read once per launch, so each test starts a new one. */
    @Before
    fun relaunch() {
        YouTubeSection::class.java
            .getDeclaredField("loaded")
            .apply { isAccessible = true }
            .setBoolean(YouTubeSection, false)
    }

    @Test
    fun musicOpensFirst() = assertEquals(AppSection.Music, YouTubeSection.current(context))

    @Test
    fun choiceOfTheOldVersionIsKept() {
        prefs.edit { putBoolean("section_selected", true) }

        assertEquals(AppSection.YouTube, YouTubeSection.current(context))
    }

    @Test
    fun chosenSectionIsRememberedOverTheOldOne() {
        prefs.edit { putBoolean("section_selected", true) }

        YouTubeSection.select(context, AppSection.Shorts)
        relaunch()

        assertEquals(AppSection.Shorts, YouTubeSection.current(context))
        assertFalse(prefs.contains("section_selected"))
    }
}
