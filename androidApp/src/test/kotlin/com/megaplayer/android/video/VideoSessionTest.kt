package com.megaplayer.android.video

import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.youTubeVideo
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class VideoSessionTest {
    private val context = RuntimeEnvironment.getApplication()
    private val first = YouTubeVideo(id = "aaaaaaaaaaa", title = "First", channel = "Channel")
    private val second = YouTubeVideo(id = "bbbbbbbbbbb", title = "Second")

    @After
    fun release() {
        InAppVideo.close(context)
        VideoSession.clear(context)
        VideoPlayerHolder.release(context)
    }

    @Test
    fun openVideoComesBackPausedAtItsPlaceWithoutLoading() {
        save()

        InAppVideo.restore(context)

        val player = checkNotNull(VideoPlayerHolder.peek())
        assertTrue(InAppVideo.visible)
        assertFalse(InAppVideo.expanded)
        assertEquals(first, player.currentMediaItem?.youTubeVideo)
        assertEquals(2, player.mediaItemCount)
        assertEquals(POSITION, player.currentPosition)
        assertEquals(DURATION, player.knownDuration)
        assertFalse(player.playWhenReady)
        assertEquals(Player.STATE_IDLE, player.playbackState)
        // The streams have to be opened at the same place.
        assertEquals(POSITION, YouTubeStreams.openingPosition(context, first.id))
    }

    @Test
    fun playerLeftFromBeforeDoesNotStartByItself() {
        save()
        VideoPlayerHolder.get(context).play()

        InAppVideo.restore(context)

        assertFalse(checkNotNull(VideoPlayerHolder.peek()).playWhenReady)
    }

    @Test
    fun leavingTheAppKeepsTheVideoAndClosingItForgetsIt() {
        save()
        InAppVideo.restore(context)
        InAppVideo.leave(context)
        assertEquals(0, VideoPlayerHolder.peek()?.mediaItemCount)
        assertEquals(POSITION, VideoSession.load(context)?.positionMs)

        InAppVideo.restore(context)
        InAppVideo.close(context)
        assertNull(VideoSession.load(context))
        InAppVideo.restore(context)
        assertFalse(InAppVideo.visible)
    }

    @Test
    fun watchedVideoAndLiveStreamDoNotComeBack() {
        assertNull(VideoSession.of(listOf(first), DURATION - 1_000, DURATION))
        assertNull(VideoSession.of(listOf(first.copy(isLive = true)), POSITION, 0))
        assertNull(VideoSession.of(emptyList(), 0, 0))
        // The length is not known until the video is loaded.
        assertNotNull(VideoSession.of(listOf(first), POSITION, 0))
    }

    private fun save() = VideoSession.save(context, SavedVideoSession(listOf(first, second), POSITION, DURATION))

    private companion object {
        const val POSITION = 1_067_000L
        const val DURATION = 2_605_000L
    }
}
