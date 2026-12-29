package com.megaplayer.android.youtube

import android.content.Context
import com.megaplayer.android.video.ResumeStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class YouTubeHistoryTest {
    private val context = RuntimeEnvironment.getApplication()

    private fun video(id: String) = YouTubeVideo(id = id, title = "Video $id", channel = "Channel", channelId = "UC$id")

    private fun stopAt(
        id: String,
        positionMs: Long,
    ) = ResumeStore.save(context, youTubeVideoUri(id), positionMs, 600_000, "Video $id", 1f)

    @Test
    fun watchedAgainMovesToTheTopAndKeepsWhatWasKnown() {
        YouTubeHistory.add(context, video("a"))
        YouTubeHistory.add(context, video("b"))
        YouTubeHistory.add(context, YouTubeVideo(id = "a", title = "Video a"))

        val watched = YouTubeHistory.watched(context)
        assertEquals(listOf("a", "b"), watched.map { it.id })
        assertEquals("Channel", watched.first().channel)
        assertEquals("UCa", watched.first().channelId)
    }

    @Test
    fun onlyVideosStoppedPartwayAreOffered() {
        listOf("finished", "started", "opened").forEach { YouTubeHistory.add(context, video(it)) }
        stopAt("finished", 595_000)
        stopAt("started", 240_000)
        stopAt("opened", 1_000)

        assertEquals(listOf("started"), YouTubeHistory.unfinished(context).map { it.first.id })
    }

    @Test
    fun removedVideoForgetsItsPlace() {
        YouTubeHistory.add(context, video("a"))
        stopAt("a", 240_000)

        YouTubeHistory.remove(context, "a")

        assertTrue(YouTubeHistory.watched(context).isEmpty())
        assertNull(ResumeStore.get(context, youTubeVideoUri("a")))
    }

    @Test
    fun videoAddressKeepsTheCaseOfTheId() {
        assertEquals("dQw4w9WgXcQ", youTubeVideoUri("dQw4w9WgXcQ").youTubeVideoId)
        assertNull(
            android.net.Uri
                .parse("content://media/external/video/media/1")
                .youTubeVideoId,
        )
    }

    @Test
    fun oldQueriesAreGivenOutOnce() {
        val prefs = context.getSharedPreferences("youtube_history", Context.MODE_PRIVATE)
        prefs.edit().putString("queries", """["рамен","котики"]""").commit()

        assertEquals(listOf("рамен", "котики"), YouTubeHistory.takeQueries(context))
        assertTrue(YouTubeHistory.takeQueries(context).isEmpty())
    }

    @Test
    fun timeLeftIsWrittenWithTheRightEnding() {
        assertEquals("Осталась 1 минута", timeLeft(20_000))
        assertEquals("Осталось 3 минуты", timeLeft(180_000))
        assertEquals("Осталось 11 минут", timeLeft(660_000))
        assertEquals("Осталась 21 минута", timeLeft(1_260_000))
        assertEquals("Осталось 1 ч 5 мин", timeLeft(3_900_000))
    }

    @Test
    fun similarVideosAlternateBetweenSources() {
        val merged = interleave(listOf(listOf(video("a"), video("b")), listOf(video("c"), video("a"), video("d"))))

        assertEquals(listOf("a", "c", "b", "d"), merged.map { it.id })
    }
}
