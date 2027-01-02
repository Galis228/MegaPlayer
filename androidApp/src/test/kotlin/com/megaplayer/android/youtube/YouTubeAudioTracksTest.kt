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
}
