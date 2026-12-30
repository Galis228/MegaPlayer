package com.megaplayer.android.youtube

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeCaptionsTest {
    private val manual = YouTubeCaptionTrack(".en", "Английский", "en", false, "https://e/1")
    private val heard = YouTubeCaptionTrack("a.en", "Английский (создано автоматически)", "en", true, "https://e/2")
    private val russian = YouTubeCaptionTrack(".ru", "Русский", "ru", false, "https://e/3")

    @Test
    fun readsTheTracks() {
        val json =
            """{"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[
            {"baseUrl":"https://e/2","name":{"runs":[{"text":"Английский (создано автоматически)"}]},
            "vssId":"a.en","languageCode":"en","kind":"asr"},
            {"baseUrl":"https://e/3","name":{"simpleText":"Русский"},"vssId":".ru","languageCode":"ru"},
            {"name":{"simpleText":"Без адреса"},"vssId":".de","languageCode":"de"}]}}}"""
        assertEquals(listOf(heard, russian), YouTubeCaptions.parseTracks(Json.parseToJsonElement(json).jsonObject))
        assertEquals(emptyList<YouTubeCaptionTrack>(), YouTubeCaptions.parseTracks(Json.parseToJsonElement("{}").jsonObject))
    }

    @Test
    fun readsTheText() {
        val json =
            """{"events":[{"tStartMs":0,"dDurationMs":9000,"id":1},
            {"tStartMs":1000,"dDurationMs":3000,"segs":[{"utf8":"hello"},{"utf8":" world"}]},
            {"tStartMs":2000,"dDurationMs":3000,"aAppend":1,"segs":[{"utf8":"\n"}]},
            {"tStartMs":2500,"dDurationMs":3000,"segs":[{"utf8":"again"}]}]}"""
        assertEquals(
            listOf(YouTubeCaption(1000, 4000, "hello world"), YouTubeCaption(2500, 5500, "again")),
            YouTubeCaptions.parseText(json),
        )
    }

    @Test
    fun showsWhatIsSaidNow() {
        val lines = listOf(YouTubeCaption(1000, 4000, "a"), YouTubeCaption(2500, 5500, "b"), YouTubeCaption(7000, 8000, "c"))
        assertEquals("", YouTubeCaptions.at(lines, 999))
        assertEquals("a", YouTubeCaptions.at(lines, 1000))
        assertEquals("a\nb", YouTubeCaptions.at(lines, 2500))
        assertEquals("b", YouTubeCaptions.at(lines, 4000))
        assertEquals("", YouTubeCaptions.at(lines, 6000))
        assertEquals("", YouTubeCaptions.at(emptyList(), 6000))
    }

    @Test
    fun keepsTheChosenLanguage() {
        val tracks = listOf(heard, manual, russian)
        assertEquals(heard, YouTubeCaptions.pick(tracks, YouTubeCaptions.Choice("a.en", "en"), "NONE", true))
        assertEquals(manual, YouTubeCaptions.pick(tracks, YouTubeCaptions.Choice(".en-GB", "en-GB"), "NONE", true))
        assertNull(YouTubeCaptions.pick(tracks, YouTubeCaptions.Choice(".de", "de"), "NONE", true))
        assertNull(YouTubeCaptions.pick(tracks, null, "ANY", true))
    }

    @Test
    fun fallsBackAndLeavesOutAutomaticOnes() {
        val german = YouTubeCaptions.Choice("", "de")
        val tracks = listOf(heard, russian)
        assertEquals(russian, YouTubeCaptions.pick(tracks, german, "ANY", true))
        assertEquals(heard, YouTubeCaptions.pick(tracks, german, "en", true))
        assertNull(YouTubeCaptions.pick(tracks, german, "en", false))
        assertNull(YouTubeCaptions.pick(tracks, YouTubeCaptions.Choice("a.en", "en"), "NONE", false))
        // Picked by hand in the menu.
        assertEquals(heard, YouTubeCaptions.pick(tracks, YouTubeCaptions.Choice("a.en", "en", picked = true), "NONE", false))
    }

    @Test
    fun decidesWhetherAVideoShowsCaptions() {
        val last = YouTubeCaptions.Choice(".en", "en")
        assertNull(YouTubeCaptions.choice(null, "en", false, "LAST", "ru"))
        assertEquals(last, YouTubeCaptions.choice(last, "en", false, "LAST", "ru"))
        assertEquals("en", YouTubeCaptions.choice(null, "en", true, "LAST", "ru")?.language)
        assertEquals("ru", YouTubeCaptions.choice(null, null, true, "LAST", "ru")?.language)
        assertEquals("uk", YouTubeCaptions.choice(last, "en", true, "uk", "ru")?.language)
    }

    @Test
    fun asksForTheReadableForm() {
        assertEquals("https://e/t?v=1&fmt=json3", YouTubeCaptions.textUrl("https://e/t?v=1&fmt=srv3"))
        assertEquals("https://e/t?fmt=json3", YouTubeCaptions.textUrl("https://e/t"))
    }
}
