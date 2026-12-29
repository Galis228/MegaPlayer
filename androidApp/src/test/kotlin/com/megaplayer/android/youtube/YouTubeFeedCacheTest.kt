package com.megaplayer.android.youtube

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class YouTubeFeedCacheTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val cache by lazy { YouTubeFeedCache { File(folder.root, "feeds") } }
    private val page =
        YouTubePage(
            items =
                listOf(
                    YouTubeVideo("a", "Видео", channel = "Канал"),
                    YouTubeChannel("b", "Канал"),
                    YouTubePlaylist("c", "Плейлист"),
                ),
            continuation = "2",
            shorts = listOf(YouTubeShort("d", "Короткое")),
        )

    @Test
    fun givesBackWhatWasSavedWithoutTheOldContinuation() =
        runBlocking {
            cache.write("home", "account", page)

            assertEquals(page.copy(continuation = null), cache.read("home", "account"))
        }

    @Test
    fun keepsAccountsApart() =
        runBlocking {
            cache.write("home", "account", page)

            assertNull(cache.read("home", "another"))
            assertNull(cache.read("subscriptions", "account"))
        }

    @Test
    fun forgetsEverythingAfterSigningOut() =
        runBlocking {
            cache.write("home", "account", page)
            cache.clear()

            assertNull(cache.read("home", "account"))
        }

    @Test
    fun brokenFileIsIgnored() =
        runBlocking {
            cache.write("home", "account", page)
            File(folder.root, "feeds/home.json").writeText("{")

            assertNull(cache.read("home", "account"))
        }

    @Test
    fun savedListStandsUntilTheNewOneArrives() {
        val feed = YouTubeFeed(CoroutineScope(Dispatchers.Unconfined))
        val answer = CompletableDeferred<YouTubePage>()

        feed.load(saved = { page }) { answer.await() }
        assertEquals(page.items, feed.items)

        val fresh = listOf(YouTubeVideo("x", "Новое"))
        answer.complete(YouTubePage(fresh))
        assertEquals(fresh, feed.items)
    }

    @Test
    fun savedListStaysWithoutAConnection() {
        val feed = YouTubeFeed(CoroutineScope(Dispatchers.Unconfined))

        feed.load(saved = { page }) { throw IOException("offline") }

        assertEquals(page.items, feed.items)
        assertEquals(RefreshResult.Failed, feed.refreshResult)
    }

    @Test
    fun withoutASavedListTheNewOneIsLoadedAsUsual() {
        val feed = YouTubeFeed(CoroutineScope(Dispatchers.Unconfined))

        feed.load(saved = { null }) { page }

        assertEquals(page.items, feed.items)
        assertEquals(false, feed.loading)
    }
}
