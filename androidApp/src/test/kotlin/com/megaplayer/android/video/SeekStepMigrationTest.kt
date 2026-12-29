package com.megaplayer.android.video

import android.app.Application
import android.content.Context
import com.megaplayer.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SeekStepMigrationTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val old = context.getSharedPreferences("video_settings", Context.MODE_PRIVATE)

    @Before
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @After
    fun tearDown() = Settings.replaceSharedForTest(null)

    @Test
    fun theOldStepIsTakenOverOnce() {
        old.edit().putInt("seek_step", 30).commit()
        VideoSettings.migrateSeekStep(context)
        assertEquals(30, VideoSettings.seekStepSec())
        assertFalse(old.contains("seek_step"))
        VideoSettings.setSeekStepSec(15)
        VideoSettings.migrateSeekStep(context)
        assertEquals(15, VideoSettings.seekStepSec())
    }

    @Test
    fun withoutAnOldStepTheDefaultStays() {
        old.edit().clear().commit()
        VideoSettings.migrateSeekStep(context)
        assertEquals(10, VideoSettings.seekStepSec())
    }
}
