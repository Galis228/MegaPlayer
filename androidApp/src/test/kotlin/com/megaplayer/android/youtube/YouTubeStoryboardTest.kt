package com.megaplayer.android.youtube

import com.megaplayer.android.youtube.YouTubeStoryboardLevel.Cell
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeStoryboardTest {
    private val board = checkNotNull(YouTubeStoryboard.parse(SPEC, durationMs = 213_000))

    @Test
    fun theLargestLevelIsShownAndTheFirstStandsIn() {
        assertEquals(160 to 90, board.sharp.frameWidth to board.sharp.frameHeight)
        assertEquals(2_000L, board.sharp.intervalMs)
        assertEquals(5, board.sharp.sheetCount)
        assertEquals("https://i.ytimg.com/sb/id/storyboard3_L2/M4.jpg?sqp=abc&sigh=rs\$third", board.sharp.sheetUrl(4))

        val rough = checkNotNull(board.rough)
        assertEquals(1, rough.sheetCount)
        assertEquals("the length divided by the number of frames", 2_130L, rough.intervalMs)
        assertEquals("https://i.ytimg.com/sb/id/storyboard3_L0/default.jpg?sqp=abc&sigh=rs\$first", rough.sheetUrl(0))
    }

    @Test
    fun aPlaceInTheVideoIsACellOfASheet() {
        val level = board.sharp

        assertEquals(Cell(0, 0, 0), level.cellAt(0))
        assertEquals(Cell(0, 0, 0), level.cellAt(1_999))
        assertEquals(Cell(0, 1, 0), level.cellAt(2_000))
        assertEquals(Cell(0, 0, 1), level.cellAt(10_000))
        assertEquals(Cell(0, 4, 4), level.cellAt(49_999))
        assertEquals(Cell(1, 0, 0), level.cellAt(50_000))
    }

    @Test
    fun theLastSheetIsNotFull() {
        // 108 frames are four sheets of 25 and eight frames more.
        assertEquals(Cell(4, 2, 1), board.sharp.cellAt(107 * 2_000L))
        assertEquals("the end belongs to the last frame", Cell(4, 2, 1), board.sharp.cellAt(10_000_000))
        assertEquals(Cell(0, 0, 0), board.sharp.cellAt(-5))
        assertEquals(Cell(0, 9, 9), checkNotNull(board.rough).cellAt(213_000))
    }

    @Test
    fun hugeFramesAreLeftToBigScreens() {
        val found = YouTubeStoryboard.parse("$SPEC|320#180#108#3#3#2000#M\$M#four|640#360#108#2#2#2000#M\$M#five", 213_000)

        assertEquals(320, found?.sharp?.frameWidth)
    }

    @Test
    fun brokenLevelsAreSkipped() {
        assertNull(YouTubeStoryboard.parse("", 1_000))
        assertNull(YouTubeStoryboard.parse("https://i.ytimg.com/sb/id", 1_000))
        assertNull(YouTubeStoryboard.parse("nonsense|48#27#100#10#10#0#default#s", 1_000))
        assertNull(YouTubeStoryboard.parse("https://a/\$L/\$N.jpg|48#27#0#10#10#1000#default#s|48#27#x", 1_000))
        assertNull("no interval and no length", YouTubeStoryboard.parse("https://a/\$L/\$N.jpg|48#27#100#10#10#0#default#s", 0))
        // The number of a level stays the one from the answer when another is skipped.
        val found = YouTubeStoryboard.parse("https://a/\$L/\$N.jpg|bad|48#27#100#10#10#1000#M\$M#s", 0)
        assertEquals("https://a/1/M0.jpg?sigh=s", found?.sharp?.sheetUrl(0))
        assertNull(found?.rough)
    }

    @Test
    fun theAnswerMayHaveNoFrames() {
        fun read(json: String) = YouTubeParser.storyboard(Json.parseToJsonElement(json).jsonObject)

        assertNull(read("{}"))
        assertNull(read("""{"storyboards":{"playerLiveStoryboardSpecRenderer":{"spec":"https://a/M${'$'}M.jpg#106#60#10#10"}}}"""))
        assertNotNull(
            read("""{"storyboards":{"playerStoryboardSpecRenderer":{"spec":"$SPEC"}},"videoDetails":{"lengthSeconds":"213"}}""")?.rough,
        )
    }

    private companion object {
        /** The shape of a real answer with other signatures. */
        const val SPEC =
            "https://i.ytimg.com/sb/id/storyboard3_L\$L/\$N.jpg?sqp=abc|48#27#100#10#10#0#default#rs\$first|" +
                "80#45#108#10#10#2000#M\$M#rs\$second|160#90#108#5#5#2000#M\$M#rs\$third"
    }
}
