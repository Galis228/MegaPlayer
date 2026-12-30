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

/** Pages of a signed-in account follow the known layout; Shorts, comments and the watch page are real shortened answers. */
class YouTubeAccountParserTest {
    @Test
    fun guideListsSubscribedChannelsAndMarksNewVideos() {
        val channels = YouTubeParser.subscriptions(account("guide"))

        assertEquals(listOf("Первый канал", "Второй канал"), channels.map { it.name })
        assertEquals(listOf(true, false), channels.map { it.hasNew })
        assertTrue(channels.all { it.subscribed })
        assertEquals("https://yt3.ggpht.com/one=s88", channels.first().avatar)
    }

    @Test
    fun homeKeepsProgressDismissTokensAndShorts() {
        val page = YouTubeParser.page(account("home"))

        val videos = page.items.filterIsInstance<YouTubeVideo>()
        assertEquals(listOf("aaaaaaaaaaa", "bbbbbbbbbbb"), videos.map { it.id })
        assertEquals(listOf(42, 100), videos.map { it.watched })
        assertEquals(listOf("old-token", "new-token"), videos.map { it.dismissToken })
        assertEquals("home-next", page.continuation)
        val short = page.shorts.single()
        assertEquals("sssssssssss", short.id)
        assertEquals("Короткое", short.title)
        assertEquals("12 тыс. просмотров", short.views)
        assertEquals(thumbnailUrl("sssssssssss"), short.thumbnail)
    }

    @Test
    fun topicsLeaveOutTheSelectedOne() {
        assertEquals(listOf(YouTubeTopic("Музыка", "music")), YouTubeParser.topics(account("home")))
        assertEquals(listOf(YouTubeTopic("Игры", "games")), YouTubeParser.topics(account("new_chips")))
    }

    @Test
    fun notificationsKnowTheirVideoAndWhetherTheyWereRead() {
        val (first, second) = YouTubeParser.notifications(account("notifications"))

        assertEquals("Новое видео: Первое", first.text)
        assertEquals("2 часа назад", first.age)
        assertEquals("aaaaaaaaaaa", first.videoId)
        assertNotNull(first.avatar)
        assertNotNull(first.thumbnail)
        assertTrue(first.unread)
        assertNull(second.videoId)
        assertFalse(second.unread)
        assertEquals(7, YouTubeParser.unseenNotifications(account("unseen")))
        assertEquals(0, YouTubeParser.unseenNotifications(JsonObject(emptyMap())))
    }

    @Test
    fun notificationListedInTwoSectionsAppearsOnce() {
        val page = account("notifications")

        val twice = YouTubeParser.notifications(JsonObject(mapOf("important" to page, "other" to page)))

        assertEquals(YouTubeParser.notifications(page), twice)
    }

    @Test
    fun saveTargetsShowWhereTheVideoIs() {
        assertEquals(
            listOf(YouTubeSaveTarget("WL", "Посмотреть позже", false), YouTubeSaveTarget("PL1", "Избранное", true)),
            YouTubeParser.saveTargets(account("save")),
        )
    }

    @Test
    fun trackingNeedsThePlaybackAddress() {
        val (playback, watchtime) = checkNotNull(YouTubeParser.tracking(account("player")))

        assertTrue(playback.contains("/playback"))
        assertTrue(watchtime.orEmpty().contains("/watchtime"))
        assertNull(YouTubeParser.tracking(JsonObject(emptyMap())))
    }

    @Test
    fun rejectedLoginIsNoticed() {
        assertTrue(YouTubeParser.isSignedOut(json("""{"responseContext":{"mainAppWebResponseContext":{"loggedOut":true}}}""")))
        assertFalse(YouTubeParser.isSignedOut(json("""{"responseContext":{"mainAppWebResponseContext":{"loggedOut":false}}}""")))
        assertFalse(YouTubeParser.isSignedOut(JsonObject(emptyMap())))
    }

    @Test
    fun watchPageKnowsTheRatingSubscriptionAndComments() {
        val page = YouTubeParser.watch(sample("watch_account"))

        assertEquals(YouTubeRating.Like, page.rating)
        assertEquals("19\u00a0млн", page.likes)
        assertEquals("2,4\u00a0млн", page.commentCount)
        assertTrue(page.commentsToken.orEmpty().startsWith("Eg0SC2RRdzR3OVdnWGNR"))
        assertEquals(true, page.channel?.subscribed)
    }

    @Test
    fun commentsAreReadWithTheirRepliesAndNextPage() {
        val page = YouTubeParser.comments(sample("comments"))

        assertEquals("2\u00a0464\u00a0351\u00a0комментарий", page.count)
        assertEquals(3, page.comments.size)
        val first = page.comments.first()
        assertEquals("@bdr8823", first.author)
        assertTrue(first.text.startsWith("My algebra teacher"))
        assertEquals("7 лет назад", first.age)
        assertEquals("78\u00a0тыс.", first.likes)
        assertEquals("809", first.replyCount)
        assertFalse(first.liked)
        page.comments.forEach {
            assertNotNull(it.avatar)
            assertTrue(it.channelId.orEmpty().startsWith("UC"))
            assertNull("A stranger cannot like", it.likeAction)
        }
        val tokens = page.comments.map { checkNotNull(it.repliesToken) }
        assertEquals(3, tokens.distinct().size)
        assertNotNull(page.continuation)
        assertFalse(page.continuation in tokens)
    }

    @Test
    fun signedInCommentsCanBeLikedAndAnswered() {
        val comment = YouTubeParser.comments(account("comments")).comments.single()

        assertTrue(comment.liked)
        assertEquals("", comment.likes)
        assertEquals("like-action", comment.likeAction)
        assertEquals("unlike-action", comment.unlikeAction)
        assertEquals("reply-params", comment.replyParams)
        assertNull(comment.repliesToken)
    }

    @Test
    fun shortsFeedStartsWithOneAndGoesOn() {
        val start = YouTubeParser.shorts(sample("shorts"))
        val next = YouTubeParser.shorts(sample("shorts_next"))

        assertEquals(listOf("ols9Z2UQXbw"), start.shorts.map { it.id })
        assertNotNull(start.continuation)
        assertEquals(listOf("Kh-5d5ibBbI", "KarX4OKuRV0", "AI5jquUGnIc", "5OfXzBZFUo8"), next.shorts.map { it.id })
        assertNotNull(next.continuation)
        assertTrue((start.shorts + next.shorts).all { it.thumbnail.orEmpty().startsWith("https://") })
    }

    @Test
    fun shortHasItsChannelAndCounts() {
        val details = YouTubeParser.shortDetails(sample("short"))

        assertEquals("Никогда не оглядывайся 😂", details.title)
        assertEquals("UCbhdo6mLnFy16cDqmDwmqYg", details.channel?.id)
        assertEquals("@jelly-fishtastic", details.channel?.name)
        assertNotNull(details.channel?.avatar)
        assertEquals("2,9\u00a0тыс.", details.likes)
        assertEquals("98", details.comments)
        assertEquals(YouTubeRating.None, details.rating)
        assertTrue(details.commentsToken.orEmpty().startsWith("4qmFsgJ"))
    }

    @Test
    fun advertisingShortsAreLeftOut() {
        val page =
            YouTubeParser.shorts(
                json(
                    """{"entries":[{"command":{"reelWatchEndpoint":{"videoId":"ad","adClientParams":{"isAd":true}}}},""" +
                        """{"command":{"reelWatchEndpoint":{"videoId":"video"}}}]}""",
                ),
            )

        assertEquals(listOf("video"), page.shorts.map { it.id })
        assertNull(page.continuation)
    }

    private fun account(part: String): JsonObject = checkNotNull(sample("account")[part]).jsonObject

    private fun sample(name: String): JsonObject = json(checkNotNull(javaClass.getResource("/youtube/$name.json")).readText())

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject
}
