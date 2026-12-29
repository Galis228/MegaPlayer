package com.megaplayer.android.video

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.megaplayer.android.youtube.YouTubeChapter
import com.megaplayer.android.youtube.YouTubeStoryboard
import com.megaplayer.android.youtube.YouTubeStoryboardLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class VideoSeekBarTest {
    private val level = YouTubeStoryboardLevel("sheet\$M", 160, 90, frameCount = 60, columns = 5, rows = 5, intervalMs = 1_000)

    private class Sheet(
        override val width: Int,
        override val height: Int,
    ) : ImageBitmap {
        override val colorSpace: ColorSpace = ColorSpaces.Srgb
        override val hasAlpha = false
        override val config = ImageBitmapConfig.Argb8888

        override fun readPixels(
            buffer: IntArray,
            startX: Int,
            startY: Int,
            width: Int,
            height: Int,
            bufferOffset: Int,
            stride: Int,
        ) = Unit

        override fun prepareToDraw() = Unit
    }

    @Test
    fun theBarHasAPartForEachChapter() {
        val chapters = listOf(YouTubeChapter("а", 0), YouTubeChapter("б", 25_000), YouTubeChapter("в", 50_000))

        assertEquals(listOf(0f..0.25f, 0.25f..0.5f, 0.5f..1f), barParts(chapters, 100_000))
        assertEquals(listOf(0f..1f), barParts(emptyList(), 100_000))
        assertEquals(listOf(0f..1f), barParts(chapters, 0))
    }

    @Test
    fun framesOutsideACutSheetAreMissing() {
        // The last sheet has two rows of five.
        val sheet = Sheet(800, 180)

        val frame = cut(sheet, level, level.cellAt(59_000))
        assertEquals(IntOffset(640, 90), frame?.offset)
        assertEquals(IntSize(160, 90), frame?.size)
        assertNull(cut(sheet, level, YouTubeStoryboardLevel.Cell(2, 0, 2)))
    }

    @Test
    fun theSheetUnderTheFingerAndItsNeighboursAreLoadedOnce() =
        runTest {
            val asked = mutableListOf<String>()
            val sheets = (0..2).associate { "sheet$it" to Sheet(800, 450) }
            val frames =
                StoryboardFrames(YouTubeStoryboard(level)) { url ->
                    asked += url
                    sheets[url]
                }
            val job = launch(Dispatchers.Unconfined) { frames.follow { 30_000 } }

            assertEquals(listOf("sheet1", "sheet2", "sheet0"), asked)
            assertSame(sheets["sheet1"], frames.frameAt(30_000)?.sheet)
            assertSame(sheets["sheet0"], frames.frameAt(0)?.sheet)
            job.cancel()
        }

    @Test
    fun aRoughFrameStandsInUntilTheSharpOneIsThere() =
        runTest {
            val roughLevel = YouTubeStoryboardLevel("rough", 48, 27, frameCount = 60, columns = 10, rows = 10, intervalMs = 1_000)
            val rough = Sheet(480, 162)
            val frames = StoryboardFrames(YouTubeStoryboard(level, roughLevel)) { url -> rough.takeIf { url == "rough" } }
            assertNull(frames.frameAt(12_000))
            val job = launch(Dispatchers.Unconfined) { frames.follow { 12_000 } }

            assertSame(rough, frames.frameAt(12_000)?.sheet)
            assertEquals(IntOffset(96, 27), frames.frameAt(12_000)?.offset)
            job.cancel()
        }
}
