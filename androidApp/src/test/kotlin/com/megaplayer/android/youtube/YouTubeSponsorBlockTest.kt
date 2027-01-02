package com.megaplayer.android.youtube

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.megaplayer.shared.playback.sponsorblock.SPONSOR_BLOCK_HIGHLIGHT
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockPart
import com.megaplayer.shared.playback.sponsorblock.saveSponsorBlockBehaviors
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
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
import java.util.UUID

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class YouTubeSponsorBlockTest {
    private val settings = Settings(MapSettings())

    /** A new one for every test: what was skipped or taken back is remembered by the video. */
    private val videoId = UUID.randomUUID().toString()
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

    private fun choose(vararg behaviors: Pair<String, SponsorBlockBehavior>) {
        settings.sponsorBlockActions = saveSponsorBlockBehaviors(mapOf(*behaviors))
    }

    private fun skipAt(ms: Long) {
        position = ms
        YouTubeSponsorBlock.skip(player, videoId)
    }

    @Before
    fun mark() {
        Settings.replaceSharedForTest(settings)
        YouTubeSponsorBlock.parts[videoId] =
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
        choose("filler" to SponsorBlockBehavior.ALWAYS)
        skipAt(31_000)
        assertEquals(listOf(40_000L to SeekParameters.EXACT), seeks)
    }

    @Test
    fun aButtonWaitsForTheUser() {
        choose("sponsor" to SponsorBlockBehavior.BUTTON)
        skipAt(11_000)
        assertEquals(0, seeks.size)
        assertEquals(videoId, YouTubeSponsorBlock.offered?.videoId)
        YouTubeSponsorBlock.skipOffered(player)
        assertEquals(listOf(20_000L to SeekParameters.EXACT), seeks)
        skipAt(21_000)
        assertNull(YouTubeSponsorBlock.offered)
    }

    @Test
    fun marksAloneChangeNothing() {
        choose("sponsor" to SponsorBlockBehavior.MARK)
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

    @Test
    fun onceMeansAButtonAfterGoingBack() {
        choose("sponsor" to SponsorBlockBehavior.ONCE)
        skipAt(11_000)
        assertEquals(1, seeks.size)
        skipAt(21_000)
        skipAt(12_000)
        assertEquals(1, seeks.size)
        assertEquals(10_000L..20_000L, YouTubeSponsorBlock.offered?.segment)
    }

    @Test
    fun anUndoneSkipIsNotCounted() {
        skipAt(11_000)
        assertEquals(1, settings.sponsorBlockSkippedCount)
        assertEquals(9_000L, settings.sponsorBlockSavedMs)
        YouTubeSponsorBlock.undo(player)
        assertEquals(0, settings.sponsorBlockSkippedCount)
        assertEquals(0L, settings.sponsorBlockSavedMs)
        skipAt(11_000)
        assertEquals(listOf(20_000L, 10_000L), seeks.map { it.first })
        assertNull(YouTubeSponsorBlock.offered)
    }

    @Test
    fun theMainMomentIsOfferedUntilItIsReached() {
        YouTubeSponsorBlock.parts[videoId] = listOf(SponsorBlockPart(30_000L..30_000L, SPONSOR_BLOCK_HIGHLIGHT))
        skipAt(5_000)
        assertNull(YouTubeSponsorBlock.highlight)
        choose(SPONSOR_BLOCK_HIGHLIGHT to SponsorBlockBehavior.BUTTON)
        skipAt(5_000)
        YouTubeSponsorBlock.goToHighlight(player)
        assertEquals(listOf(30_000L to SeekParameters.EXACT), seeks)
        assertEquals(0, settings.sponsorBlockSkippedCount)
        skipAt(30_000)
        assertNull(YouTubeSponsorBlock.highlight)
    }
}
