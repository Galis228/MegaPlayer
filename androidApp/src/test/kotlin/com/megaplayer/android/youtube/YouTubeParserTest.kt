package com.megaplayer.android.youtube

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The samples are real answers of the web version, shortened to a few entries. */
class YouTubeParserTest {
    @Test
    fun searchMixesChannelsAndVideosWithoutShorts() {
        val page = YouTubeParser.page(sample("search"))

        val videos = page.items.filterIsInstance<YouTubeVideo>()
        assertTrue(videos.isNotEmpty())
        videos.forEach(::assertComplete)
        assertTrue(videos.all { it.isLive || it.length.isNotBlank() })
        assertNotNull(page.continuation)
    }

    @Test
    fun nextSearchPageContinuesTheList() {
        val page = YouTubeParser.page(sample("s_cont"))

        assertEquals(3, page.items.size)
        assertNotNull(page.continuation)
    }

    @Test
    fun channelSearchShowsSubscribersInsteadOfTheHandle() {
        val channels = YouTubeParser.page(sample("s_chan")).items.filterIsInstance<YouTubeChannel>()

        assertEquals(3, channels.size)
        channels.forEach {
            assertTrue(it.name.isNotBlank())
            assertTrue(it.avatar.orEmpty().startsWith("https://"))
            assertFalse(it.subscribers.startsWith("@"))
        }
        assertTrue(channels.first().subscribers.contains("подписчик"))
    }

    @Test
    fun playlistSearchKeepsTheVideoCount() {
        val playlist =
            YouTubeParser
                .page(sample("s_pl"))
                .items
                .filterIsInstance<YouTubePlaylist>()
                .first()

        assertEquals("The Universe and Space stuff", playlist.title)
        assertEquals("55 видео", playlist.count)
        assertTrue(playlist.channel.startsWith("Kurzgesagt"))
        assertNotNull(playlist.thumbnail)
    }

    @Test
    fun streamsAreMarkedLive() {
        val videos = YouTubeParser.page(sample("s_live")).items.filterIsInstance<YouTubeVideo>()

        assertTrue(videos.isNotEmpty())
        assertTrue(videos.all { it.isLive })
        assertTrue(videos.all { it.length.isBlank() })
    }

    @Test
    fun watchPageHasTheChannelAndRelatedVideos() {
        val page = YouTubeParser.watch(sample("next"))

        assertTrue(page.title.isNotBlank())
        assertTrue(page.meta.contains("просмотр"))
        assertTrue(
            page.channel
                ?.id
                .orEmpty()
                .startsWith("UC"),
        )
        assertTrue(
            page.channel
                ?.subscribers
                .orEmpty()
                .isNotBlank(),
        )
        val related = page.related.items.filterIsInstance<YouTubeVideo>()
        assertTrue(related.isNotEmpty())
        related.forEach(::assertComplete)
        assertNotNull(page.related.continuation)
    }

    @Test
    fun channelPageFillsInItsOwnNameAndSortOrders() {
        val page = YouTubeParser.channelPage(sample("chanv"), "UCsXVk37bltHxD1rDPwtNM8Q")

        assertTrue(page.channel.name.startsWith("Kurzgesagt"))
        assertEquals("25,9\u00a0млн подписчиков", page.channel.subscribers)
        assertEquals("407 видео", page.videoCount)
        assertNotNull(page.channel.avatar)
        assertNotNull(page.banner)
        assertEquals(listOf("Новые", "Популярные", "Старые"), page.sorts.map { it.title })
        assertTrue(page.sorts.first().selected)
        val videos = page.videos.items.filterIsInstance<YouTubeVideo>()
        assertEquals(3, videos.size)
        videos.forEach {
            assertComplete(it)
            assertEquals(page.channel.id, it.channelId)
            assertTrue(it.views.contains("просмотр"))
        }
        assertNotNull(page.videos.continuation)
    }

    @Test
    fun sortedChannelVideosAndPlaylistsAreRead() {
        assertEquals(3, YouTubeParser.page(sample("chan_pop")).items.size)
        assertTrue(YouTubeParser.page(sample("chanpl")["contents"]).items.all { it is YouTubePlaylist })
    }

    @Test
    fun playlistPageListsItsVideos() {
        val page = YouTubeParser.playlistPage(sample("playlist"))

        assertEquals("The Universe and Space stuff", page.title)
        val videos = page.videos.items.filterIsInstance<YouTubeVideo>()
        assertEquals(3, videos.size)
        videos.forEach(::assertComplete)
    }

    @Test
    fun descriptionKeepsItsLinks() {
        val description = YouTubeParser.watch(sample("watch_description")).description

        assertTrue(description.text.startsWith("Что такое нейроны"))
        assertEquals(
            listOf(
                YouTubeLinkTarget.Web("https://www.patreon.com/3blue1brown"),
                YouTubeLinkTarget.Moment(885_000),
                YouTubeLinkTarget.Video("bbbbbbbbbbb"),
                YouTubeLinkTarget.Channel("UCabc"),
            ),
            description.links.map { it.target },
        )
        val moment = description.links[1]
        assertEquals("14:45", description.text.substring(moment.start, moment.end))
        assertTrue(description.views.endsWith("просмотров"))
        assertTrue(description.date.contains("2017"))
    }

    @Test
    fun unknownAnswerGivesAnEmptyPage() {
        val page = YouTubeParser.page(JsonObject(emptyMap()))

        assertTrue(page.items.isEmpty())
        assertNull(page.continuation)
    }

    private fun assertComplete(video: YouTubeVideo) {
        assertEquals(11, video.id.length)
        assertTrue(video.title.isNotBlank())
        assertTrue("${video.title}: no channel", video.channel.isNotBlank())
        assertTrue("${video.title}: channel ${video.channelId}", video.channelId?.startsWith("UC") != false)
        assertTrue(video.thumbnail.orEmpty().startsWith("https://"))
        assertTrue("${video.title}: ${video.meta}", video.meta.isNotBlank())
    }

    private fun sample(name: String): JsonObject =
        Json
            .parseToJsonElement(checkNotNull(javaClass.getResource("/youtube/$name.json")).readText())
            .jsonObject
}
