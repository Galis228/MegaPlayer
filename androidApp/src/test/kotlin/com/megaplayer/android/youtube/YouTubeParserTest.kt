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
    fun channelHeaderHasTheHandleTheMarkAndTheTabs() {
        val page = YouTubeParser.channelPage(sample("chan_home"), KURZGESAGT)

        assertEquals("@kurzgesagt", page.handle)
        assertTrue(page.verified)
        assertTrue(page.description.startsWith("Animation videos"))
        assertTrue(page.description.contains("nothing is boring"))
        assertEquals("shop.kgs.link/cool и ещё 7 ссылок", page.links)
        assertNotNull(page.aboutToken)
        // Shows and the shop are left out.
        assertEquals(
            listOf(
                YouTubeChannelTab.Home,
                YouTubeChannelTab.Videos,
                YouTubeChannelTab.Shorts,
                YouTubeChannelTab.Playlists,
                YouTubeChannelTab.Posts,
            ),
            page.tabs.keys.toList(),
        )
        assertEquals("EgZzaG9ydHPyBgUKA5oBAA==", page.tabs[YouTubeChannelTab.Shorts])
        assertEquals(YouTubeChannelTab.Home, page.selected)
        assertEquals(YouTubeChannelTab.Videos, YouTubeParser.channelPage(sample("chanv"), KURZGESAGT).selected)
    }

    @Test
    fun channelHomeHasTheTrailerAndShelves() {
        val items = home("chan_home", KURZGESAGT)

        val trailer = items.first() as YouTubeTrailer
        assertEquals("Kurzgesagt Channel Trailer", trailer.video.title)
        assertTrue(trailer.description.startsWith("Well."))
        assertComplete(trailer.video)
        val shelves = items.filterIsInstance<YouTubeShelf>()
        assertEquals(items.size - 1, shelves.size)
        assertEquals(YouTubeChannelTab.Videos, shelves.first { it.title == "Видео" }.tab)
        assertEquals("PLFs4vir_WsTzcfD7ZE8uO3yX-GCKUk9xZ", shelves.first { it.title == "Our Best Stuff" }.playlistId)
        shelves.flatMap { it.items }.filterIsInstance<YouTubeVideo>().forEach(::assertComplete)
        assertTrue(shelves.first { it.title == "Shorts" }.items.all { it is YouTubeShort })
        val channels = shelves.first { it.title == "Good Stuff" }.items.map { it as YouTubeChannel }
        assertTrue(channels.all { it.name.isNotBlank() && it.subscribers.contains("подписчик") })
        val posts = shelves.first { it.title == "Записи" }
        assertEquals(YouTubeChannelTab.Posts, posts.tab)
        assertTrue(posts.items.all { it is YouTubePost })
    }

    @Test
    fun channelOnAirStartsWithItsStream() {
        val shelves = home("chan_live", "UCLA_DiR1FfKNvjuUpBHmylQ").map { it as YouTubeShelf }

        assertTrue((shelves.first().items.single() as YouTubeVideo).isLive)
        assertTrue(shelves.first().title.isBlank())
        // One shelf may mix videos and Shorts.
        val mixed = shelves.last().items
        mixed.filterIsInstance<YouTubeVideo>().also { assertTrue(it.isNotEmpty()) }.forEach(::assertComplete)
        assertTrue(mixed.filterIsInstance<YouTubeShort>().let { shorts -> shorts.isNotEmpty() && shorts.all { it.title.isNotBlank() } })
    }

    @Test
    fun postsKeepTheirPicturesVideosAndLinks() {
        val page = YouTubeParser.channelItems(sample("chan_posts")["contents"], YouTubeChannel(KURZGESAGT, "Kurzgesagt"))
        val posts = page.items.map { it as YouTubePost }

        assertEquals(3, posts.size)
        assertNotNull(page.continuation)
        posts.forEach {
            assertTrue(it.author.startsWith("Kurzgesagt"))
            assertTrue(it.text.isNotBlank())
            assertTrue(it.age.contains("назад"))
            assertTrue(it.likes.isNotBlank())
        }
        assertEquals(1, posts[0].images.size)
        assertTrue(posts[1].images.size > 1)
        assertEquals("39", posts[1].comments)
        val link = posts[1].links.single()
        assertEquals("https://shop.kgs.link/space-artbook", posts[1].text.substring(link.start, link.end))
        assertEquals(YouTubeLinkTarget.Web("https://shop.kgs.link/space-artbook"), link.target)
        assertComplete(checkNotNull(posts[2].video))
    }

    @Test
    fun pollKeepsItsAnswers() {
        val post = YouTubeParser.channelItems(sample("chan_poll"), YouTubeChannel("UC", "")).items.single() as YouTubePost

        assertEquals(listOf("Yes, ban it.", "No, but ban the \"Lunge\" Enchantment.", "No, allow it all."), post.choices)
        assertTrue(post.votes.endsWith("голосов"))
    }

    @Test
    fun channelAboutHasLinksDateAndViews() {
        val about = YouTubeParser.channelAbout(sample("chan_about"))

        assertTrue(about.description.startsWith("Animation videos"))
        assertEquals(YouTubeChannelLink("Shop", "shop.kgs.link/cool", "https://shop.kgs.link/cool"), about.links.first())
        assertTrue(about.links.all { "youtube.com/redirect" !in it.url })
        assertTrue(about.joined.contains("2013"))
        assertTrue(about.views.endsWith("просмотров"))
        assertEquals("Германия", about.country)
    }

    @Test
    fun videosForSponsorsAreMarked() {
        val (paid, free) = YouTubeParser.page(sample("sponsors")["contents"]).items.map { it as YouTubeVideo }

        assertTrue(paid.sponsorsOnly)
        assertTrue(paid.meta.isNotBlank() && "спонсоров" !in paid.meta)
        assertFalse(free.sponsorsOnly)
    }

    /** Written by hand from what other parsers read: the saved answers have only the new shape. */
    @Test
    fun oldEntryForSponsorsIsMarkedAndKept() {
        val entry =
            """{"videoRenderer": {"videoId": "a", "title": {"simpleText": "A"}, "isPlayable": false,
                "badges": [{"metadataBadgeRenderer": {"style": "BADGE_STYLE_TYPE_MEMBERS_ONLY", "label": "Members only"}}]}}"""

        val video = YouTubeParser.page(Json.parseToJsonElement(entry)).items.single() as YouTubeVideo

        assertTrue(video.sponsorsOnly)
    }

    @Test
    fun playerTellsWhenAVideoIsForSponsors() {
        assertTrue(YouTubeParser.refusedForSponsors(sample("sponsors_player")))
        assertFalse(YouTubeParser.refusedForSponsors(sample("sponsors")))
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

    private fun home(
        sample: String,
        channelId: String,
    ): List<YouTubeItem> {
        val root = sample(sample)
        return YouTubeParser.channelItems(root["contents"], YouTubeParser.channelPage(root, channelId).channel).items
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

    private companion object {
        const val KURZGESAGT = "UCsXVk37bltHxD1rDPwtNM8Q"
    }
}
