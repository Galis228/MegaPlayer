package com.megaplayer.android.video

import android.app.Application
import android.content.Context
import androidx.core.content.edit
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.android.youtube.YouTubeQualityChoice
import com.megaplayer.android.youtube.YouTubeSection
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.StartSection
import com.russhwolf.settings.MapSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VideoSettingsMigrationTest {
    private val context = RuntimeEnvironment.getApplication()
    private val settings = Settings(MapSettings())
    private val video = context.getSharedPreferences("video_settings", Context.MODE_PRIVATE)
    private val youTube = context.getSharedPreferences("youtube_settings", Context.MODE_PRIVATE)

    @Before
    fun replace() = Settings.replaceSharedForTest(settings)

    @After
    fun restore() = Settings.replaceSharedForTest(null)

    @Test
    fun savedValuesWinOnceAndLaterChangesStay() {
        video.edit {
            putBoolean("background_play", true)
            putBoolean("auto_pip", false)
            putString("library_sort", "Size")
        }
        youTube.edit {
            putBoolean("sponsor_block", false)
            putInt("max_height", 1080)
            putString("captions_language", "en")
        }
        VideoSettingsMigration.run(context, settings)
        assertTrue(settings.videoBackgroundPlay)
        assertFalse(settings.videoAutoPip)
        assertEquals("Size", settings.videoLibrarySort)
        assertFalse(settings.youtubeSponsorBlock)
        assertEquals(1080, settings.videoQualityWifi)
        assertEquals(1080, settings.videoQualityMobile)
        assertEquals("en", youTube.getString("captions_language", null))

        settings.videoQualityMobile = 480
        settings.youtubeSponsorBlock = true
        VideoSettingsMigration.run(context, settings)
        assertEquals(480, settings.videoQualityMobile)
        assertTrue(settings.youtubeSponsorBlock)
    }

    @Test
    fun nothingSavedKeepsTheDefaults() {
        VideoSettingsMigration.run(context, settings)
        assertTrue(settings.videoAutoPip)
        assertFalse(settings.videoBackgroundPlay)
        assertEquals(0, settings.videoQualityWifi)
    }

    @Test
    fun qualityOfThePlayerIsForAllNetworksUntilTheyDiffer() {
        YouTubeQualityChoice.choose(mobile = true, height = 720)
        assertEquals(720, YouTubeQualityChoice.maxHeight(mobile = false))
        settings.videoQualityMobile = 360
        YouTubeQualityChoice.choose(mobile = false, height = null)
        assertNull(YouTubeQualityChoice.maxHeight(mobile = false))
        assertEquals(360, YouTubeQualityChoice.maxHeight(mobile = true))
    }

    @Test
    fun theNextVideoWaitsOnlyWhenAsked() {
        assertFalse(VideoPlayerRules.stopsAtEnd(sleeps = false, autoplay = true, Player.REPEAT_MODE_OFF))
        assertTrue(VideoPlayerRules.stopsAtEnd(sleeps = false, autoplay = false, Player.REPEAT_MODE_OFF))
        assertFalse(VideoPlayerRules.stopsAtEnd(sleeps = false, autoplay = false, Player.REPEAT_MODE_ALL))
        assertTrue(VideoPlayerRules.stopsAtEnd(sleeps = true, autoplay = true, Player.REPEAT_MODE_ONE))
    }

    @Test
    fun aHiddenShortsSectionOpensYouTube() {
        assertEquals(AppSection.Shorts, YouTubeSection.firstSection(StartSection.LAST, AppSection.Shorts, shortsHidden = false))
        assertEquals(AppSection.YouTube, YouTubeSection.firstSection(StartSection.LAST, AppSection.Shorts, shortsHidden = true))
        assertEquals(AppSection.YouTube, YouTubeSection.firstSection(StartSection.SHORTS, AppSection.Music, shortsHidden = true))
        assertEquals(AppSection.Music, YouTubeSection.firstSection(StartSection.MUSIC, AppSection.YouTube, shortsHidden = false))
    }
}
