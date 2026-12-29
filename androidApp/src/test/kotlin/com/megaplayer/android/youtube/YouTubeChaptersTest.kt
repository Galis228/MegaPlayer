package com.megaplayer.android.youtube

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeChaptersTest {
    @Test
    fun chaptersOfTheSeekBarComeFirst() {
        val chapters = YouTubeParser.watch(page(bar = bar("DESCRIPTION_CHAPTERS"), panel = PANEL, description = TIMES)).chapters

        assertEquals(listOf("Начало", "Конец"), chapters.map { it.title })
        assertEquals(listOf(0L, 61_500L), chapters.map { it.startMs })
        assertEquals("https://i.ytimg.com/vi/x/hqdefault_1.jpg", chapters.first().thumbnail)
    }

    @Test
    fun chaptersThatYouTubeFoundItselfCountToo() {
        assertEquals(2, YouTubeParser.watch(page(bar = bar("AUTO_CHAPTERS"))).chapters.size)
        assertTrue(YouTubeParser.watch(page(bar = bar("HEATSEEKER"))).chapters.isEmpty())
    }

    @Test
    fun thePanelReplacesAMissingBar() {
        val chapters = YouTubeParser.watch(page(panel = PANEL, description = TIMES)).chapters

        assertEquals(listOf("Первая", "Вторая"), chapters.map { it.title })
        // The second one has no address to jump to, only the written time.
        assertEquals(listOf(0L, 3_725_000L), chapters.map { it.startMs })
    }

    @Test
    fun theDescriptionIsTheLastResort() {
        assertEquals(listOf("Раз", "Два", "Три"), YouTubeParser.watch(page(description = TIMES)).chapters.map { it.title })
        assertTrue(YouTubeParser.watch(page()).chapters.isEmpty())
    }

    @Test
    fun descriptionsAreWrittenInManyWays() {
        fun read(text: String) = YouTubeChapters.fromDescription(text).map { it.title to it.startMs / 1000 }
        val expected = listOf("Вступление" to 0L, "10 советов" to 75L, "Итоги (кратко)" to 3_661L)

        assertEquals(expected, read("Текст\n\n00:00 Вступление\n01:15 10 советов\n1:01:01 Итоги (кратко)\nhttps://a.b"))
        assertEquals(expected, read("▶ [0:00] - Вступление\r\n▶ [1:15] - 10 советов\r\n▶ [1:01:01] - Итоги (кратко)"))
        assertEquals(expected, read("0:00 - 1:15 Вступление\n1:15 – 1:01:01 10 советов\n1:01:01 – 1:10:00 Итоги (кратко)"))
        assertEquals(expected, read("Вступление 0:00\n10 советов — 1:15\nИтоги (кратко) (1:01:01)"))
        assertEquals(
            expected,
            read("Лучшее: 5:00\n5:00 лучший момент\n0:00 Вступление\n1:15 10 советов\n1:01:01 Итоги (кратко)\n0:30 ошибка"),
        )
    }

    @Test
    fun descriptionsThatBreakTheRulesHaveNoChapters() {
        fun count(text: String) = YouTubeChapters.fromDescription(text).size

        assertEquals("two are not enough", 0, count("0:00 Раз\n1:00 Два"))
        assertEquals("must begin with the video", 0, count("0:05 Раз\n1:00 Два\n2:00 Три"))
        assertEquals("shorter than ten seconds", 0, count("0:00 Раз\n0:09 Два\n2:00 Три"))
        assertEquals("not a time", 0, count("0:00 Раз\n0:75 Два\n2:00 Три"))
        assertEquals("no titles", 0, count("0:00\n1:00\n2:00"))
        assertEquals(0, count(""))
    }

    @Test
    fun timesHaveMinutesAndSeconds() {
        assertEquals(3_723_000L, YouTubeChapters.parseTime("1:02:03"))
        assertEquals(5_999_000L, YouTubeChapters.parseTime(" 99:59 "))
        assertNull(YouTubeChapters.parseTime("12"))
        assertNull(YouTubeChapters.parseTime("1:60"))
        assertNull(YouTubeChapters.parseTime(""))
    }

    @Test
    fun thePlayerGetsOnlyChaptersInsideTheVideo() {
        val chapters =
            listOf(YouTubeChapter("б", 60_000), YouTubeChapter("а", 0), YouTubeChapter("в", 60_000), YouTubeChapter("г", 100_000))

        assertEquals(listOf("а", "б"), chapters.within(100_000).map { it.title })
        assertEquals("the length is not known yet", 3, chapters.within(0).size)
        assertTrue("one part is no division", chapters.within(50_000).isEmpty())
    }

    @Test
    fun aChapterLastsUntilTheNext() {
        val chapters = listOf(YouTubeChapter("а", 0), YouTubeChapter("б", 60_000))

        assertEquals(0, chapters.indexAt(0))
        assertEquals(0, chapters.indexAt(59_999))
        assertEquals(1, chapters.indexAt(60_000))
        assertEquals(1, chapters.indexAt(Long.MAX_VALUE))
        assertEquals(-1, emptyList<YouTubeChapter>().indexAt(5))
    }

    private fun bar(key: String) =
        """{"playerOverlayRenderer":{"decoratedPlayerBarRenderer":{"decoratedPlayerBarRenderer":{"playerBar":
        {"multiMarkersPlayerBarRenderer":{"markersMap":[{"key":"OTHER","value":{}},{"key":"$key","value":{"chapters":[
        {"chapterRenderer":{"title":{"simpleText":"Начало"},"timeRangeStartMillis":0,
        "thumbnail":{"thumbnails":[{"url":"https://i.ytimg.com/vi/x/hqdefault_1.jpg","width":168,"height":94}]}}},
        {"chapterRenderer":{"title":{"simpleText":"Без времени"}}},
        {"chapterRenderer":{"title":{"simpleText":"Конец"},"timeRangeStartMillis":61500}}]}}]}}}}}}"""

    private fun page(
        bar: String = "{}",
        panel: String = "[]",
        description: String = "",
    ): JsonObject =
        Json
            .parseToJsonElement(
                """{"playerOverlays":$bar,"engagementPanels":$panel,"contents":{"twoColumnWatchNextResults":{"results":{"results":
                {"contents":[{"videoSecondaryInfoRenderer":{"attributedDescription":{"content":"$description"}}}]}}}}}""",
            ).jsonObject

    private companion object {
        const val TIMES = "0:00 Раз\\n0:20 Два\\n0:40 Три"
        const val PANEL =
            """[{"engagementPanelSectionListRenderer":{"panelIdentifier":"engagement-panel-macro-markers-problem-walkthroughs",
            "content":{"macroMarkersListRenderer":{"contents":[
            {"macroMarkersListItemRenderer":{"title":{"simpleText":"Чужая"},"timeDescription":{"simpleText":"0:10"}}},
            {"macroMarkersListItemRenderer":{"title":{"simpleText":"Чужая 2"},"timeDescription":{"simpleText":"0:20"}}}]}}}},
            {"engagementPanelSectionListRenderer":{"panelIdentifier":"engagement-panel-macro-markers-description-chapters",
            "content":{"macroMarkersListRenderer":{"contents":[
            {"macroMarkersListItemRenderer":{"title":{"runs":[{"text":"Пер"},{"text":"вая"}]},"timeDescription":{"simpleText":"0:00"},
            "onTap":{"watchEndpoint":{"videoId":"x","startTimeSeconds":0}}}},
            {"macroMarkersListItemRenderer":{"title":{"simpleText":"Вторая"},"timeDescription":{"simpleText":"1:02:05"}}}]}}}}]"""
    }

    @Test
    fun findsTimesInComments() {
        val text = "Лучшее 2:15 и 1:02:03, счёт 12:99, в 10:00:00 конец"
        val found = YouTubeChapters.moments(text, 2 * 3_600_000L)
        assertEquals(listOf("2:15", "1:02:03"), found.map { text.substring(it.start, it.end) })
        assertEquals(
            listOf(YouTubeLinkTarget.Moment(135_000L), YouTubeLinkTarget.Moment(3_723_000L)),
            found.map { it.target },
        )
        assertEquals(3, YouTubeChapters.moments(text, null).size)
    }
}
