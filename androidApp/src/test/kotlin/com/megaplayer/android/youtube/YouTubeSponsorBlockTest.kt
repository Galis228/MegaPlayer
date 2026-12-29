package com.megaplayer.android.youtube

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class YouTubeSponsorBlockTest {
    private val context = RuntimeEnvironment.getApplication()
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
        YouTubeSponsorBlock.skip(context, player, "sponsored")
    }

    @After
    fun forget() {
        YouTubeSponsorBlock.segments.clear()
        YouTubeSponsorBlock.forgetSkip()
    }

    @Test
    fun aSkipThatLandsTooEarlyIsNotRepeated() {
        YouTubeSponsorBlock.segments["sponsored"] = listOf(10_000L..20_000L)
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
}
