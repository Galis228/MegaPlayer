package com.megaplayer.android.video

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.megaplayer.android.youtube.YouTubeStreams
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class VideoQueueProgressTest {
    private val context = RuntimeEnvironment.getApplication()
    private val first = Uri.parse("content://media/external/video/media/1")
    private val second = Uri.parse("content://media/external/video/media/2")

    @After
    fun release() = VideoPlayerHolder.release(context)

    @Test
    fun nextVideoStartsWhereItWasLeftAndThePreviousOneKeepsItsPlace() {
        ResumeStore.save(context, first, 100_000, HOUR, "First", 1f)
        ResumeStore.save(context, second, 200_000, HOUR, "Second", 1f)
        val player = playerAt(300_000)

        player.seekToNextMediaItem()

        assertEquals(1, player.currentMediaItemIndex)
        assertEquals(200_000, player.currentPosition)
        assertEquals(300_000, ResumeStore.startPosition(context, first))
        assertEquals(200_000, ResumeStore.startPosition(context, second))
    }

    @Test
    fun finishedVideoStartsFromTheBeginning() {
        ResumeStore.save(context, second, HOUR, HOUR, "Second", 1f)
        val player = playerAt(0)

        player.seekToNextMediaItem()

        assertEquals(0, player.currentPosition)
    }

    @Test
    fun movingOnFromAnUnplayableFilePreparesThePlayer() {
        val player = playerAt(0)
        assertEquals(Player.STATE_IDLE, player.playbackState)

        player.seekToNextMediaItem()

        assertNotEquals(Player.STATE_IDLE, player.playbackState)
    }

    @Test
    fun playButtonStartsAFailedVideoAgainInsteadOfPausingIt() {
        val player = playerAt(0)
        player.play()

        player.togglePlayback()

        assertNotEquals(Player.STATE_IDLE, player.playbackState)
        assertTrue(player.playWhenReady)
    }

    @Test
    fun videoThatNeverLoadedKeepsItsWatchedMark() {
        ResumeStore.save(context, first, HOUR, HOUR, "First", 1f)
        playerAt(0)

        VideoPlayerHolder.saveProgress(context)

        assertEquals(HOUR, ResumeStore.get(context, first)?.durationMs)
    }

    @Test
    fun stepIsExactWhileOtherSeeksStillGoToTheNearestKeyFrame() {
        val player = playerAt(20_000)
        val used = mutableListOf<SeekParameters>()
        player.addListener(
            object : Player.Listener {
                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    used += player.seekParameters
                }
            },
        )

        player.seekBy(5_000)
        player.seekTo(60_000)

        assertEquals(listOf(SeekParameters.EXACT, SeekParameters.CLOSEST_SYNC), used)
    }

    @Test
    fun openingAFileForgetsTheSoundOnlyChoiceOfYouTube() {
        YouTubeStreams.audioOnly = true

        VideoPlayback.playFiles(context, listOf(first), listOf("First"), 0)

        assertFalse(YouTubeStreams.audioOnly)
    }

    private fun playerAt(positionMs: Long): ExoPlayer =
        VideoPlayerHolder.get(context).apply {
            setMediaItems(listOf(first, second).map(MediaItem::fromUri))
            seekTo(0, positionMs)
        }

    private companion object {
        const val HOUR = 3_600_000L
    }
}
