package com.megaplayer.android.youtube

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockPart
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockAction
import com.russhwolf.settings.MapSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class YouTubeSponsorBlockTest {
    private val settings = Settings(MapSettings())
    private var position = 0L
    private var parameters = SeekParameters.CLOSEST_SYNC
    private val seeks = mutableListOf<Pair<Long, SeekParameters>>()

    /** A player that stays where it is put. */
    private val player =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ExoPlayer::class.java)) { _, method, args ->
            when (method.name) {
                "getDuration" -> 60_000L
                "getCurrentPosition" -> position
                "getSeekParameters" -> parameters
                "setSeekParameters" -> parameters = args[0] as SeekParameters
                "seekTo" -> seeks += (args[0] as Long) to parameters
                else -> error(method.name)
            }.let { if (it is Unit || it is Boolean) null else it }
        } as ExoPlayer

    private fun skipAt(ms: Long) {
        position = ms
        YouTubeSponsorBlock.skip(player, "sponsored")
    }

    @Before
    fun mark() {
        Settings.replaceSharedForTest(settings)
        YouTubeSponsorBlock.parts["sponsored"] =
            listOf(SponsorBlockPart(10_000L..20_000L, "sponsor"), SponsorBlockPart(30_000L..40_000L, "filler"))
    }

    @After
    fun forget() {
        YouTubeSponsorBlock.parts.clear()
        YouTubeSponsorBlock.forgetSkip()
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun aSkipThatLandsTooEarlyIsNotRepeated() {
        skipAt(5_000)
        skipAt(10_200)
        assertEquals(listOf(20_000L to SeekParameters.EXACT), seeks)
        assertEquals(SeekParameters.CLOSEST_SYNC, parameters)
        skipAt(17_000)
        skipAt(17_500)
        assertEquals(1, seeks.size)
        // Watched on and wound back: it is skipped once more.
        skipAt(21_000)
        skipAt(12_000)
        assertEquals(2, seeks.size)
    }

    @Test
    fun onlyChosenKindsAreSkipped() {
        skipAt(5_000)
        skipAt(31_000)
        assertEquals(emptyList<Any>(), seeks)
        settings.sponsorBlockCategories = "filler"
        skipAt(31_000)
        assertEquals(listOf(40_000L to SeekParameters.EXACT), seeks)
    }

    @Test
    fun aButtonWaitsForTheUser() {
        settings.sponsorBlockAction = SponsorBlockAction.BUTTON
        skipAt(11_000)
        assertEquals(0, seeks.size)
        assertEquals("sponsored", YouTubeSponsorBlock.offered?.videoId)
        YouTubeSponsorBlock.skipOffered(player)
        assertEquals(listOf(20_000L to SeekParameters.EXACT), seeks)
        skipAt(21_000)
        assertNull(YouTubeSponsorBlock.offered)
    }

    @Test
    fun marksAloneChangeNothing() {
        settings.sponsorBlockAction = SponsorBlockAction.MARK
        skipAt(11_000)
        assertEquals(0, seeks.size)
        assertNull(YouTubeSponsorBlock.offered)
    }

    @Test
    fun withoutSecondsThereIsNothingToUndo() {
        settings.sponsorBlockUndoSeconds = 0
        skipAt(11_000)
        assertEquals(1, seeks.size)
        assertNull(YouTubeSponsorBlock.lastSkip)
    }
}
