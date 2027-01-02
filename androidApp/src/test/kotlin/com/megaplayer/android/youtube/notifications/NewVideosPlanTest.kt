package com.megaplayer.android.youtube.notifications

import com.megaplayer.android.youtube.YouTubeNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewVideosPlanTest {
    @Test
    fun firstLookOnlyRemembers() {
        val plan = planNewVideos(listOf(entry("1"), entry("2")), known = null)

        assertTrue(plan.show.isEmpty())
        assertEquals(listOf("1", "2"), plan.known)
    }

    @Test
    fun laterOnlyUnseenUnreadVideosAreShown() {
        val loaded =
            listOf(
                entry("new"),
                entry("read", unread = false),
                entry("comment", aboutComment = true),
                entry("post", videoId = null),
                entry("old"),
            )
        val plan = planNewVideos(loaded, known = listOf("old", "older"))

        assertEquals(listOf("new"), plan.show.map { it.id })
        assertEquals(listOf("new", "read", "comment", "post", "old", "older"), plan.known)
    }

    @Test
    fun emptyFirstListStillCountsAsSeen() {
        val first = planNewVideos(emptyList(), known = null)

        assertEquals(listOf("1"), planNewVideos(listOf(entry("1")), first.known).show.map { it.id })
    }

    @Test
    fun quietHoursCanCrossMidnight() {
        assertTrue(isQuietHour(23, start = 23, end = 8))
        assertTrue(isQuietHour(3, start = 23, end = 8))
        assertFalse(isQuietHour(8, start = 23, end = 8))
        assertTrue(isQuietHour(13, start = 13, end = 15))
        assertFalse(isQuietHour(15, start = 13, end = 15))
        assertFalse(isQuietHour(5, start = 5, end = 5))
    }

    private fun entry(
        id: String,
        videoId: String? = "video-$id",
        unread: Boolean = true,
        aboutComment: Boolean = false,
    ) = YouTubeNotification(id, "text", "", null, null, videoId, unread, aboutComment)
}
