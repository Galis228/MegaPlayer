package com.megaplayer.android.youtube

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class YouTubeFeedTest {
    private val feed = YouTubeFeed(CoroutineScope(Dispatchers.Unconfined))
    private val ids get() = feed.items.joinToString("") { it.id }

    private fun page(
        ids: String,
        continuation: String? = null,
    ) = YouTubePage(ids.map { YouTubeVideo(it.toString(), title = "Видео") }, continuation)

    private fun seen(ids: String) = SeenVideos().apply { ids.forEach { add(it.toString()) } }

    @Test
    fun refreshPutsUnseenVideosFirstWhenYouTubeRepeatsItself() {
        feed.load { page("abcdefghijklmn") }

        feed.refresh(seen = seen("ab")) { page("abcdefghijklmn") }

        assertEquals("cdefghijklmnab", ids)
        assertEquals(RefreshResult.Updated, feed.refreshResult)
    }

    @Test
    fun refreshTakesTheNextPagesWhenTooLittleIsNew() {
        feed.load { page("abcd") }
        val asked = mutableListOf<String>()

        feed.refresh(
            more = {
                asked += it
                if (it == "2") page("defgh", "3") else page("ijklmnop", "4")
            },
            seen = seen("abcd"),
        ) { page("abcd", "2") }

        assertEquals(listOf("2", "3"), asked)
        assertEquals("efghijklmnopabcd", ids)
        feed.loadMore()
        assertEquals("4", asked.last())
    }

    @Test
    fun whenEverythingWasSeenTheOldestComesFirst() {
        feed.load { page("abcd") }

        feed.refresh(seen = seen("dcab")) { page("abcd") }

        assertEquals("dcab", ids)
    }

    @Test
    fun oldListStaysUntilTheNewOneArrives() {
        val answer = CompletableDeferred<YouTubePage>()
        feed.load(more = { page("") }) { page("ab", "2") }

        feed.refresh { answer.await() }

        assertTrue(feed.refreshing)
        assertFalse(feed.loading)
        assertEquals("ab", ids)
        answer.complete(page("xa"))
        assertFalse(feed.refreshing)
        assertEquals("xa", ids)
    }

    @Test
    fun failedRefreshKeepsTheOldListAndItsContinuation() {
        feed.load(more = { page("cd") }) { page("ab", "2") }

        feed.refresh(more = { page("zz") }) { throw IOException("offline") }

        assertEquals("ab", ids)
        assertEquals(RefreshResult.Failed, feed.refreshResult)
        assertEquals(1, feed.refreshes)
        assertFalse(feed.failed)
        feed.loadMore()
        assertEquals("abcd", ids)
    }

    @Test
    fun failedNextPageDoesNotSpoilTheRefresh() {
        feed.load { page("ab") }

        feed.refresh(more = { throw IOException("offline") }, seen = seen("ab")) { page("abc", "2") }

        assertEquals("cab", ids)
        assertTrue(feed.hasMore)
    }

    @Test
    fun hiddenVideoDoesNotComeBackWithARefresh() {
        feed.load { page("abc") }
        feed.remove(feed.items[1])

        feed.refresh { page("dabc") }

        assertEquals("dac", ids)
    }

    @Test
    fun sameSubscriptionsAreReportedAsNothingNew() {
        feed.load { page("abc") }

        feed.refresh { page("abc") }

        assertEquals("abc", ids)
        assertEquals(RefreshResult.NothingNew, feed.refreshResult)
    }

    @Test
    fun everyRefreshWithoutAnAccountStartsFromOtherVideos() {
        val watched = listOf("a", "b", "c", "d", "e", "f", "g")

        assertEquals(listOf("a", "b", "c"), seeds(watched, 0))
        assertEquals(listOf("d", "e", "f"), seeds(watched, 1))
        assertEquals(listOf("g", "a", "b"), seeds(watched, 2))
        assertEquals(listOf("a"), seeds(listOf("a"), 5))
        assertTrue(seeds(emptyList(), 1).isEmpty())
    }

    @Test
    fun listsOfSeveralVideosBecomeOne() {
        val joined = join(listOf(page("abc", "1"), page("xay"), page("w", "3")), watched = setOf("x"))

        assertEquals("awbcy", joined.items.joinToString("") { it.id })
        assertEquals("1 3", joined.continuation)
        assertNull(join(listOf(page("a")), emptySet()).continuation)
    }
}
