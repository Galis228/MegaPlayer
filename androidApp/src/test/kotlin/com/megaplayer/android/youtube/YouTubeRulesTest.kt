package com.megaplayer.android.youtube

import com.megaplayer.shared.playback.sponsorblock.SponsorBlockStretch
import com.megaplayer.shared.settings.SponsorBlockBehavior
import com.metrolist.innertubex.InnerTube
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeRulesTest {
    private fun video(
        age: String = "",
        live: Boolean = false,
        watched: Int? = null,
    ) = YouTubeVideo(id = "id", title = "Видео", age = age, isLive = live, watched = watched)

    @Test
    fun onlyVideosYoungerThanADayAreFromToday() {
        listOf("20 секунд назад", "5 минут назад", "1 час назад", "3 часа назад", "23 hours ago").forEach {
            assertTrue(it, isFromToday(it))
        }
        listOf("1 день назад", "2 недели назад", "6 месяцев назад", "7 лет назад", "2 days ago", "").forEach {
            assertFalse(it, isFromToday(it))
        }
    }

    @Test
    fun subscriptionFiltersPickTheirVideos() {
        assertTrue(SubscriptionFilter.All.matches(video(age = "2 года назад")))
        assertTrue(SubscriptionFilter.Today.matches(video(live = true)))
        assertFalse(SubscriptionFilter.Today.matches(video(age = "1 день назад")))
        assertTrue(SubscriptionFilter.Live.matches(video(live = true)))
        assertFalse(SubscriptionFilter.Live.matches(video()))
        assertTrue(SubscriptionFilter.Unfinished.matches(video(watched = 42)))
        assertFalse(SubscriptionFilter.Unfinished.matches(video(watched = 100)))
        assertFalse(SubscriptionFilter.Unfinished.matches(video()))
    }

    private fun markedAt(
        segments: List<LongRange>,
        position: Long,
        duration: Long,
    ): LongRange? =
        YouTubeSponsorBlock.stretchAt(segments.map { SponsorBlockStretch(it, SponsorBlockBehavior.ALWAYS) }, position, duration)?.range

    @Test
    fun markedPartIsFoundOnlyInsideIt() {
        val segments = listOf(10_000L..20_000L, 50_000L..60_000L)

        assertNull(markedAt(segments, 9_999, 100_000))
        assertEquals(10_000L..20_000L, markedAt(segments, 10_000, 100_000))
        assertEquals(50_000L..60_000L, markedAt(segments, 55_000, 100_000))
        // Landing right before the end must not skip again.
        assertNull(markedAt(segments, 19_600, 100_000))
        assertNull(markedAt(segments, 20_000, 100_000))
    }

    @Test
    fun partReachingPastTheEndIsIgnored() {
        assertNull(markedAt(listOf(10_000L..90_000L), 15_000, 60_000))
        assertEquals(50_000L..60_500L, markedAt(listOf(50_000L..60_500L), 55_000, 60_000))
    }

    @Test
    fun requestsAreSignedWithTheAccount() {
        val session =
            InnerTube.SessionSnapshot(
                cookie = "SAPISID=abcDEF/123",
                sapisid = "abcDEF/123",
                authUser = "1",
                delegatedSessionId = "page",
            )

        val headers = YouTubeRequests.accountHeaders(session, 1_700_000_000)

        assertEquals("SAPISIDHASH 1700000000_129d30fe4e1fd8f954ce9cf639d6a22e196872aa", headers["Authorization"])
        assertEquals("SAPISID=abcDEF/123", headers["Cookie"])
        assertEquals("1", headers["X-Goog-AuthUser"])
        assertEquals("page", headers["X-Goog-PageId"])
    }

    @Test
    fun withoutALoginNothingIsSigned() {
        assertTrue(YouTubeRequests.accountHeaders(InnerTube.SessionSnapshot(), 1).isEmpty())
        assertFalse("X-Goog-PageId" in YouTubeRequests.accountHeaders(InnerTube.SessionSnapshot(cookie = "c", sapisid = "s"), 1))
    }
}
