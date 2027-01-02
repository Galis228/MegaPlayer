package com.megaplayer.android.youtube.download

import com.megaplayer.android.youtube.PictureSizes
import com.megaplayer.android.youtube.YouTubeVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class VideoDownloadTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val audio = StreamFormat(140, lastModified = 5, size = 100)
    private val video = StreamFormat(136, lastModified = 5, size = 900)

    private fun download(
        id: String = "abcdefghijk",
        state: DownloadState = DownloadState.Queued,
        height: Int? = 720,
        transfer: Transfer = Transfer(),
        addedAt: Long = 0,
    ) = VideoDownload(YouTubeVideo(id = id, title = "Видео"), height, state, transfer = transfer, addedAt = addedAt)

    @Test
    fun `options go from the best quality down and end with the sound`() {
        val options =
            downloadOptions(
                StreamFacts(listOf(360, 720, 1080), mapOf(720 to 130_000_000L), audioBytes = 10_000_000, durationMs = 600_000),
            )
        assertEquals(listOf(1080, 720, 360, null), options.map { it.height })
        assertEquals(DownloadOption(720, 140_000_000, exact = true), options[1])
        assertEquals(DownloadOption(1080, 270_000_000, exact = false), options[0])
        assertEquals(DownloadOption(null, 10_000_000, exact = true), options.last())
    }

    @Test
    fun `sizes are guessed by the length and left out when that is unknown too`() {
        val known = downloadOptions(StreamFacts(listOf(720), emptyMap(), audioBytes = null, durationMs = 80_000))
        assertEquals(DownloadOption(720, 13_000_000, exact = false), known.first())
        val unknown = downloadOptions(StreamFacts(listOf(720), emptyMap(), audioBytes = null, durationMs = 0))
        assertTrue(unknown.all { it.bytes == null })
    }

    @Test
    fun `options are named by the quality and keep the height of the picture`() {
        val sizes = PictureSizes(listOf(360, 640, 644), width = 1280, height = 640)
        val options = downloadOptions(StreamFacts(listOf(360, 640, 644), emptyMap(), null, durationMs = 0, stepOf = sizes::stepOf))
        assertEquals(listOf(720 to 644, 480 to 360, null to null), options.map { it.step to it.height })
        assertEquals("720p", download(height = 640).quality)
        assertEquals("360p", download(height = 640, transfer = Transfer(height = 640, step = 360)).quality)
    }

    @Test
    fun `sizes read well`() {
        assertEquals("1,2 ГБ", sizeText(1_230_000_000))
        assertEquals("340 МБ", sizeText(340_900_000))
        assertEquals("1 КБ", sizeText(10))
        assertEquals("0 КБ", sizeText(0))
    }

    @Test
    fun `a download goes on only in the same encoding`() {
        val saved = Transfer(listOf(DownloadPart(PartKind.Audio, audio, 100, done = true), DownloadPart(PartKind.Video, video, 300)))
        val same = listOf(PartKind.Audio to audio, PartKind.Video to video)
        assertEquals(400, saved.adopt(same).received)
        assertFalse(saved.losesTo(same))

        val other = listOf(PartKind.Audio to audio.copy(itag = 251), PartKind.Video to video.copy(lastModified = 6))
        assertTrue(saved.losesTo(other))
        // The sound is complete, so it stays whatever is offered.
        assertEquals(100, saved.adopt(other).received)
        assertEquals(listOf(true, false), saved.adopt(other).parts.map { it.done })

        assertEquals(0, saved.adopt(listOf(PartKind.Both to StreamFormat(18))).received)
    }

    @Test
    fun `progress is told by bytes or by time`() {
        val bytes = Transfer(listOf(DownloadPart(PartKind.Audio, audio, 100, done = true), DownloadPart(PartKind.Video, video, 400)))
        assertEquals(0.5f, bytes.progress)
        val time = Transfer(listOf(DownloadPart(PartKind.Audio, audio.copy(size = null), 7, positionMs = 250)), durationMs = 1_000)
        assertEquals(0.25f, time.progress)
        assertNull(time.copy(durationMs = 0).progress)
        assertEquals(99, percent(download(transfer = Transfer(listOf(DownloadPart(PartKind.Audio, audio, 100))))))
    }

    @Test
    fun `the end of a stream without a size is told by time`() {
        val part = DownloadPart(PartKind.Video, video.copy(size = null), received = 10, positionMs = 59_000)
        assertTrue(isWhole(part, 60_000))
        assertFalse(isWhole(part.copy(positionMs = 40_000), 60_000))
        assertFalse(isWhole(part, 0))
        assertFalse(isWhole(part.copy(format = video), 60_000))
    }

    @Test
    fun `a stream is resumed a little earlier when only bytes are known`() {
        val part = DownloadPart(PartKind.Video, video, received = 450)
        assertEquals(270_000, resumePosition(part, 600_000))
        assertEquals(0, resumePosition(part, 40_000))
        assertEquals(1_234, resumePosition(part.copy(positionMs = 1_234), 600_000))
        assertEquals(0, resumePosition(part.copy(received = 0, positionMs = 5), 600_000))
    }

    @Test
    fun `saved sound replaces a video only when nothing better is possible`() {
        val sound = download(state = DownloadState.Done, height = null)
        assertFalse(sound.replacesStream(audioOnly = false, online = true, chosen = false))
        assertTrue(sound.replacesStream(audioOnly = true, online = true, chosen = false))
        assertTrue(sound.replacesStream(audioOnly = false, online = false, chosen = false))
        assertTrue(sound.replacesStream(audioOnly = false, online = true, chosen = true))
        assertTrue(download(state = DownloadState.Done).replacesStream(audioOnly = false, online = true, chosen = false))
        assertFalse(download(state = DownloadState.Running).replacesStream(audioOnly = false, online = false, chosen = true))
    }

    @Test
    fun `the queue keeps its order and finished videos follow it`() {
        val all =
            listOf(
                download("video-one", DownloadState.Done, addedAt = 1),
                download("video-two", addedAt = 3),
                download("video-three", addedAt = 2),
                download("video-four", DownloadState.Done, addedAt = 4),
            )
        assertEquals("video-three", all.nextQueued()?.id)
        assertEquals(listOf("video-three", "video-two", "video-four", "video-one"), shownFirst(all).map { it.id })
    }

    @Test
    fun `downloads survive a restart and a lost file is noticed`() {
        val files = DownloadFiles(folder.root)
        val whole = Transfer(listOf(DownloadPart(PartKind.Audio, audio, 100, done = true)))
        files.save(download("cut-off-now", DownloadState.Running, transfer = Transfer(listOf(DownloadPart(PartKind.Video, video, 300)))))
        files.part("cut-off-now", PartKind.Video).writeBytes(ByteArray(200))
        files.save(download("finished-ok", DownloadState.Done, transfer = whole, addedAt = 1))
        files.part("finished-ok", PartKind.Audio).writeBytes(ByteArray(100))
        files.save(download("lost-a-file", DownloadState.Done, transfer = whole, addedAt = 2))
        File(folder.root, "broken-info").mkdirs()

        val loaded = DownloadFiles(folder.root).load()
        assertEquals(listOf("cut-off-now", "finished-ok", "lost-a-file"), loaded.map { it.id })
        assertEquals(DownloadState.Queued, loaded[0].state)
        assertEquals(200, loaded[0].transfer.received)
        assertEquals(DownloadState.Done, loaded[1].state)
        assertEquals(DownloadState.Failed to DownloadError.Missing, loaded[2].state to loaded[2].error)
        assertFalse(File(folder.root, "broken-info").exists())

        files.delete("finished-ok")
        assertFalse(files.directory("finished-ok").exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `an id cannot lead out of the directory`() {
        DownloadFiles(folder.root).directory("../../music")
    }
}
