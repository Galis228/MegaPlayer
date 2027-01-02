package com.megaplayer.android.youtube

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.SilenceMediaSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class YouTubeVideoSourceTest {
    private val player = ExoPlayer.Builder(RuntimeEnvironment.getApplication()).build()
    private val opened = AtomicInteger()
    private val closed = AtomicInteger()
    private val video = YouTubeVideo(id = "abcdefghijk", title = "Title", channel = "Channel")

    @After
    fun release() = player.release()

    @Test
    fun streamsAreLookedUpWhenThePlayerGetsToTheVideo() {
        player.setMediaSource(source { silence() }, 30_000)
        assertEquals(0, opened.get())

        player.prepare()
        waitFor { player.playbackState == Player.STATE_READY }

        assertEquals(60_000, player.duration)
        assertEquals(30_000, player.currentPosition)
        // The queue goes on showing the video, not the address of its stream.
        assertEquals(video, player.currentMediaItem?.youTubeVideo)
        assertEquals("Title", player.mediaMetadata.title.toString())
    }

    @Test
    fun preparingAgainAfterAFailureAsksForNewStreams() {
        var working = false
        player.setMediaSource(source { if (working) silence() else throw IOException("expired") })
        player.prepare()
        waitFor { player.playerError != null }

        val causes = generateSequence<Throwable>(checkNotNull(player.playerError as PlaybackException)) { it.cause }
        assertTrue(causes.any { it is YouTubeOpenException && it.message == "expired" })

        working = true
        player.prepare()
        waitFor { player.playbackState == Player.STATE_READY }
        assertEquals(2, opened.get())
    }

    @Test
    fun interruptedLookupIsTriedAgain() {
        player.setMediaSource(source { if (opened.get() == 1) throw CancellationException("network changed") else silence() })
        player.prepare()

        waitFor { player.playbackState == Player.STATE_READY }
        assertEquals(2, opened.get())
    }

    @Test
    fun lookupInterruptedAgainEndsWithAnErrorInsteadOfLoadingForever() {
        player.setMediaSource(source { throw CancellationException("network changed") })
        player.prepare()

        waitFor { player.playerError != null }
    }

    @Test
    fun removedVideoClosesItsStreams() {
        player.setMediaSource(source { silence() })
        player.prepare()
        waitFor { player.playbackState == Player.STATE_READY }

        player.clearMediaItems()

        waitFor { closed.get() == 1 }
    }

    @Test
    fun streamsFoundTooLateAreClosed() {
        val answer = CompletableDeferred<OpenedYouTubeVideo>()
        player.setMediaSource(
            YouTubeVideoSource(video.toMediaItem()) {
                opened.incrementAndGet()
                // The lookup itself does not notice that nobody needs it any more.
                withContext(NonCancellable) { answer.await() }
            },
        )
        player.prepare()
        waitFor { opened.get() == 1 }

        player.clearMediaItems()
        shadowOf(Looper.getMainLooper()).idle()
        answer.complete(silence())

        waitFor { closed.get() == 1 }
    }

    private fun source(open: () -> OpenedYouTubeVideo) =
        YouTubeVideoSource(video.toMediaItem()) {
            opened.incrementAndGet()
            open()
        }

    private fun silence() = OpenedYouTubeVideo(SilenceMediaSource(60_000_000)) { closed.incrementAndGet() }

    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Timed out: state=${player.playbackState} error=${player.playerError}" }
            // The player's own timers follow this clock, which stands still by itself.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(10))
            Thread.sleep(10)
        }
    }
}
