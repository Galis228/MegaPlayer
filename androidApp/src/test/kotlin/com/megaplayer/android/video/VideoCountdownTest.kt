package com.megaplayer.android.video

import android.app.Application
import android.net.Uri
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.shared.settings.Settings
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy
import java.util.concurrent.TimeUnit

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VideoCountdownTest {
    private val settings = Settings(MapSettings())
    private val screen = Any()
    private var following = 1
    private var repeat = Player.REPEAT_MODE_OFF
    private var waitsAtEnd = false
    private val calls = mutableListOf<String>()

    private val player =
        Proxy.newProxyInstance(javaClass.classLoader, arrayOf(ExoPlayer::class.java)) { _, method, args ->
            when (method.name) {
                "getNextMediaItemIndex" -> following
                "getCurrentMediaItemIndex" -> 0
                "getRepeatMode" -> repeat
                "getMediaItemAt" -> MediaItem.fromUri(Uri.parse("content://video/${args[0]}"))
                "setPauseAtEndOfMediaItems" -> null.also { waitsAtEnd = args[0] as Boolean }
                "seekToNextMediaItem", "play" -> null.also { calls += method.name }
                "seekTo" -> null.also { calls += "seekTo ${args.toList()}" }
                "hashCode" -> 1
                "equals" -> false
                else -> error(method.name)
            }
        } as ExoPlayer
    private val rules by lazy { VideoPlayerRules(player) }

    @Before
    fun show() {
        Settings.replaceSharedForTest(settings)
        rules.setShown(screen, true)
        rules.setSeen(screen, true)
    }

    @After
    fun restore() {
        rules.countdown.cancel()
        Settings.replaceSharedForTest(null)
    }

    private fun end() = rules.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM)

    private fun pass(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(seconds, TimeUnit.SECONDS)

    @Test
    fun countsAndGoesOnOnce() {
        assertTrue(waitsAtEnd)
        end()
        assertEquals(5, rules.countdown.left?.seconds)
        pass(4)
        assertEquals(1, rules.countdown.left?.seconds)
        assertEquals(emptyList<String>(), calls)
        pass(1)
        assertEquals(listOf("seekToNextMediaItem", "play"), calls)
        assertNull(rules.countdown.left)
        pass(60)
        assertEquals(2, calls.size)
    }

    @Test
    fun cancelLeavesTheVideoToBeWatchedAgain() {
        end()
        rules.countdown.cancel()
        pass(60)
        assertEquals(emptyList<String>(), calls)
        assertTrue(rules.finished)
        rules.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        assertEquals(listOf("seekTo [0, 0]"), calls)
        assertFalse(rules.finished)
    }

    @Test
    fun leavingTheScreenCancelsForGood() {
        end()
        pass(2)
        rules.setShown(screen, false)
        rules.setSeen(screen, false)
        assertNull(rules.countdown.left)
        rules.setShown(screen, true)
        rules.setSeen(screen, true)
        pass(60)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun theMiniPlayerCountsOn() {
        end()
        pass(2)
        rules.setSeen(screen, false)
        pass(60)
        assertEquals(listOf("seekToNextMediaItem", "play"), calls)
    }

    @Test
    fun oneScreenMayReplaceAnother() {
        rules.setSeen("other", true)
        rules.setSeen(screen, false)
        assertTrue(waitsAtEnd)
        rules.setSeen("other", false)
        assertFalse(waitsAtEnd)
    }

    @Test
    fun aSeekCancels() {
        end()
        val place = Player.PositionInfo(null, 0, null, null, 0, 0L, 0L, C.INDEX_UNSET, C.INDEX_UNSET)
        rules.onPositionDiscontinuity(place, place, Player.DISCONTINUITY_REASON_SEEK)
        pass(60)
        assertEquals(emptyList<String>(), calls)
        assertFalse(rules.finished)
    }

    @Test
    fun anEmptiedQueueCancels() {
        end()
        following = C.INDEX_UNSET
        rules.update()
        pass(60)
        assertEquals(emptyList<String>(), calls)
    }

    @Test
    fun choosesWhatFollowsTheEnd() {
        fun after(
            sleeps: Boolean = false,
            autoplay: Boolean = true,
            repeat: Int = Player.REPEAT_MODE_OFF,
            hasNext: Boolean = true,
            seen: Boolean = true,
            seconds: Int = 5,
        ) = videoEnd(sleeps, autoplay, repeat, hasNext, seen, seconds)
        assertEquals(VideoEnd.COUNT_DOWN, after())
        assertEquals(VideoEnd.COUNT_DOWN, after(repeat = Player.REPEAT_MODE_ALL, autoplay = false))
        assertEquals(VideoEnd.STOP, after(sleeps = true))
        assertEquals(VideoEnd.STOP, after(autoplay = false))
        assertEquals(VideoEnd.GO_ON, after(repeat = Player.REPEAT_MODE_ONE, autoplay = false))
        assertEquals(VideoEnd.GO_ON, after(hasNext = false))
        assertEquals(VideoEnd.GO_ON, after(seen = false))
        assertEquals(VideoEnd.GO_ON, after(seconds = 0))
    }
}
