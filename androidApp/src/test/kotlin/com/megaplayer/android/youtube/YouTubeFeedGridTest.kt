package com.megaplayer.android.youtube

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeFeedGridTest {
    private fun video(id: String) = YouTubeVideo(id, id)

    private val channel = YouTubeChannel("c", "c")

    @Test
    fun `an upright phone has one column, a wider place more`() {
        assertEquals(FeedLayout(1, 2, 3), feedLayout(411f, uprightPhone = true, fontScale = 1f))
        assertEquals(1, feedLayout(320f, uprightPhone = false, fontScale = 1f).columns)
        assertEquals(2, feedLayout(520f, uprightPhone = false, fontScale = 1f).columns)
        assertEquals(FeedLayout(3, 4, 6), feedLayout(800f, uprightPhone = false, fontScale = 1f))
        assertEquals(3, feedLayout(1280f, uprightPhone = false, fontScale = 1f).columns)
    }

    @Test
    fun `large letters make the cards wider`() {
        assertEquals(2, feedLayout(740f, uprightPhone = false, fontScale = 2f).columns)
    }

    @Test
    fun `cards are equal and keep the gaps`() {
        val cell = 300f
        val cards =
            (0 until 3).map { place ->
                val (start, end) = cellPadding(place, 3, edge = 12f, gap = 16f)
                place * cell + start to (place + 1) * cell - end
            }
        assertEquals(12f, cards.first().first, 0.01f)
        assertEquals(888f, cards.last().second, 0.01f)
        cards.zipWithNext { a, b -> assertEquals(16f, b.first - a.second, 0.01f) }
        cards.forEach { (start, end) -> assertEquals(281.33f, end - start, 0.01f) }
    }

    @Test
    fun `cards start a new line after an entry of full width`() {
        val items = listOf(video("a"), channel, video("b"), video("c"), video("d"))
        assertEquals(listOf(0, 0, 0, 1, 0), cardPlaces(items, columns = 2))
    }

    @Test
    fun `short videos come after the first full line`() {
        val items = listOf(channel, video("a"), video("b"), video("c"))
        assertEquals(1, countBeforeShorts(items, columns = 1))
        assertEquals(3, countBeforeShorts(items, columns = 2))
        assertEquals(4, countBeforeShorts(items, columns = 6))
        assertEquals(0, countBeforeShorts(emptyList(), columns = 1))
    }
}
