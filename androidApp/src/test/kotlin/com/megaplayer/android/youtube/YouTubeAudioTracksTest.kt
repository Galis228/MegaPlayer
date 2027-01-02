package com.megaplayer.android.youtube

import com.megaplayer.android.youtube.YouTubeAudioTrack.Kind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeAudioTracksTest {
    private fun audio(
        id: String,
        content: String,
        default: Boolean = false,
    ) = """{"itag":140,"mimeType":"audio/mp4","xtags":"acont=$content:lang=${id.substringBefore('.')}",""" +
        """"audioTrack":{"id":"$id","displayName":"$id","audioIsDefault":$default}}"""

    private fun answer(vararg formats: String) =
        """{"videoDetails":{"videoId":"abc"},"streamingData":{"formats":[{"itag":18}],"hlsManifestUrl":"h",""" +
            """"adaptiveFormats":[{"itag":137,"mimeType":"video/mp4"},${formats.joinToString(",")}]}}"""

    private fun tracks(vararg formats: String) = YouTubeAudioTracks.parse(Json.parseToJsonElement(answer(*formats)).jsonObject)

    @Test
    fun `the original comes first and every track once`() {
        val found =
            tracks(
                audio("ru.10", "dubbed-auto", default = true),
                audio("de-DE.3", "dubbed"),
                audio("en-US.4", "original"),
                audio("en-US.4", "original"),
            )
        assertEquals(listOf("en-US.4", "de-DE.3", "ru.10"), found.map { it.id })
        assertEquals(listOf("Английский", "Немецкий", "Русский"), found.map { it.title })
        assertEquals(listOf(Kind.Original, Kind.Dubbed, Kind.AutoDubbed), found.map { it.kind })
    }

    @Test
    fun `tracks of one language are told apart`() {
        val titles = tracks(audio("es-ES.3", "dubbed"), audio("es-MX.3", "dubbed")).map { it.title }
        assertEquals(2, titles.distinct().size)
        assertTrue(titles.all { it.startsWith("Испанский") || it.contains("испанский") })
    }

    @Test
    fun `a video without marked tracks has none to choose from`() {
        assertEquals(emptyList<YouTubeAudioTrack>(), tracks("""{"itag":140,"mimeType":"audio/mp4"}"""))
    }

    @Test
    fun `only the chosen track is left in an answer`() {
        val answer = answer(audio("ru.10", "dubbed-auto"), audio("en-US.4", "original"))
        val kept = YouTubeAudioTracks.keepTrack(answer) { "ru.10".takeIf { _ -> it == "abc" } }
        assertTrue("ru.10" in kept)
        assertTrue("video/mp4" in kept)
        assertFalse("en-US.4" in kept)
        assertFalse("hlsManifestUrl" in kept)
        assertFalse("\"formats\"" in kept)
        assertEquals(answer, YouTubeAudioTracks.keepTrack(answer) { null })
        assertEquals("not json", YouTubeAudioTracks.keepTrack("not json") { "ru.10" })
    }

    private val master =
        """
        #EXTM3U
        #EXT-X-MEDIA:URI="https://host/234/en",TYPE=AUDIO,GROUP-ID="234",LANGUAGE="en-US",NAME="English (US) original",DEFAULT=YES,YT-EXT-AUDIO-CONTENT-ID="en-US.4"
        #EXT-X-MEDIA:URI="https://host/234/ru",TYPE=AUDIO,GROUP-ID="234",LANGUAGE="ru",NAME="Русский - dubbed-auto",DEFAULT=NO,YT-EXT-AUDIO-CONTENT-ID="ru.10"
        #EXT-X-MEDIA:URI="/233/ru",TYPE=AUDIO,GROUP-ID="233",LANGUAGE="ru",NAME="Русский - dubbed-auto",DEFAULT=NO,YT-EXT-AUDIO-CONTENT-ID="ru.10"
        #EXT-X-MEDIA:URI="https://host/subs",TYPE=SUBTITLES,GROUP-ID="vtt",LANGUAGE="ru",NAME="Русский"
        #EXT-X-STREAM-INF:BANDWIDTH=1,AUDIO="234"
        https://host/video
        """.trimIndent()

    @Test
    fun `voices made by YouTube are found in the playlist`() {
        val found = YouTubeAudioTracks.parsePlaylist("https://host/master", master)
        assertEquals(listOf("https://host/233/ru", "https://host/234/en", "https://host/234/ru"), found.map { it.second })
        assertEquals("https://host/234/ru", found.last { it.first.id == "ru.10" }.second)
        val merged = YouTubeAudioTracks.merge(tracks(audio("en-US.4", "original")) + found.map { it.first })
        assertEquals(listOf("en-US.4", "ru.10"), merged.map { it.id })
        assertEquals(listOf("Английский", "Русский"), merged.map { it.title })
        assertEquals(listOf(Kind.Original, Kind.AutoDubbed), merged.map { it.kind })
    }

    @Test
    fun `a lone track is no choice`() {
        assertEquals(emptyList<YouTubeAudioTrack>(), YouTubeAudioTracks.merge(tracks(audio("en-US.4", "original"))))
    }
}
