package com.megaplayer.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VideoButtonsTest {
    private val all = VideoButton.entries.toSet()
    private val screen = VideoButtonSpace(640f, 360f, seekHeight = 52f)

    private fun moved(
        x: Int,
        y: Int,
        size: Int = 100,
    ) = VideoButtonLayout().with(VideoButton.LOCK, VideoButtonLook(sizePercent = size, place = VideoButtonPlace(x, y)))

    @Test
    fun layout_survivesSaving() {
        val layout =
            VideoButtonLayout()
                .with(VideoButton.PLAY, VideoButtonLook(visible = false, sizePercent = 150, opacityPercent = 40, icon = 2))
                .with(VideoButton.PIP, VideoButtonLook(place = VideoButtonPlace(500, 250)))
        assertEquals(layout, VideoButtonLayout.read(layout.save()))
    }

    @Test
    fun usualLayout_isSavedAsNothing() {
        val changed = VideoButtonLayout().with(VideoButton.PLAY, VideoButtonLook(icon = 1))
        assertEquals("", changed.with(VideoButton.PLAY, VideoButtonLook()).save())
    }

    @Test
    fun garbage_leavesTheUsualLook() {
        listOf("", "nonsense", "[]", "{", "{\"play\":7}", "{\"button of tomorrow\":{\"size\":150}}").forEach {
            assertEquals(VideoButtonLayout(), VideoButtonLayout.read(it), it)
        }
        val look = VideoButtonLayout.read("""{"play":{"size":9000,"opacity":"x","visible":null,"icon":-3,"x":5000}}""")[VideoButton.PLAY]
        assertEquals(VideoButtonLook(sizePercent = 200), look)
    }

    @Test
    fun usualLayout_standsWhereItAlwaysDid() {
        val boxes = VideoButtonLayout().arrange(all, screen)
        assertEquals(VideoButtonBox(8f, 8f, 48f), boxes[VideoButton.BACK])
        assertEquals(VideoButtonBox(592f, 12f, 40f), boxes[VideoButton.MORE])
        assertEquals(VideoButtonBox(292f, 152f, 56f), boxes[VideoButton.PLAY])
        assertEquals(VideoButtonBox(172f, 160f, 40f), boxes[VideoButton.PREVIOUS])
        assertEquals(VideoButtonBox(16f, 312f, 40f), boxes[VideoButton.LOCK])
        assertEquals(VideoButtonBox(584f, 312f, 40f), boxes[VideoButton.PIP])
    }

    @Test
    fun row_closesUpBehindAMovedOrHiddenButton() {
        assertEquals(16f, moved(500, 300).arrange(all, screen)[VideoButton.FULLSCREEN]?.left)
        val hidden = VideoButtonLayout().with(VideoButton.LOCK, VideoButtonLook(visible = false)).arrange(all, screen)
        assertNull(hidden[VideoButton.LOCK])
        assertEquals(16f, hidden[VideoButton.FULLSCREEN]?.left)
    }

    @Test
    fun movedButton_staysOnTheScreenAndOffTheSeekBar() {
        val space = screen.copy(safe = VideoEdges(left = 30f, top = 10f))
        for (x in 0..1000 step 100) {
            for (y in 0..1000 step 20) {
                for (size in listOf(60, 100, 200)) {
                    val layout = moved(x, y, size)
                    val box = assertNotNull(layout.arrange(all, space)[VideoButton.LOCK])
                    assertTrue(box.left >= 30f && box.right <= 640f && box.top >= 10f && box.bottom <= 360f, "$x $y $size $box")
                    val seekBottom = layout.seekBottom(all, space)
                    assertTrue(box.bottom <= seekBottom - space.seekHeight || box.top >= seekBottom, "$x $y $size $box")
                }
            }
        }
    }

    @Test
    fun rows_fitIntoANarrowScreen() {
        val narrow = VideoButtonSpace(320f, 640f, seekHeight = 52f)
        val usual = VideoButtonLayout().arrange(all, narrow)
        assertEquals(40f, usual[VideoButton.SPEED]?.size)
        assertEquals(56f, usual[VideoButton.PLAY]?.size)
        val double = VideoButtonLook(sizePercent = 200)
        val large = VideoButton.entries.fold(VideoButtonLayout()) { layout, button -> layout.with(button, double) }
        val boxes = large.arrange(all, narrow)
        assertTrue(boxes.values.all { it.left >= 0f && it.right <= 320f })
        VideoButtonRow.entries.forEach { row ->
            val inRow = boxes.filterKeys { it.row == row }.values.sortedBy { it.left }
            assertFalse(inRow.zipWithNext().any { (a, b) -> a.right > b.left + 0.01f }, "$row")
        }
    }

    @Test
    fun droppedButton_snapsToTheGridOrGoesHome() {
        val home = VideoButtonLayout().arrange(all, screen).getValue(VideoButton.LOCK)
        assertNull(snappedPlace(home.centerX + 8f, home.centerY - 8f, screen, home))
        assertEquals(VideoButtonPlace(500, 500), snappedPlace(326f, 173f, screen, home))
    }

    @Test
    fun nudge_goesToTheNextGridLine() {
        val between = VideoButtonBox(305f, 155f, 40f)
        assertEquals(VideoButtonPlace(531, 486), nudgedPlace(between, 1, 0, screen))
        assertEquals(VideoButtonPlace(500, 486), nudgedPlace(between, -1, 0, screen))
        assertEquals(VideoButtonPlace(500, 556), nudgedPlace(VideoButtonBox(300f, 160f, 40f), 0, 1, screen))
    }

    @Test
    fun finger_findsTheNearestButton() {
        val boxes = VideoButtonLayout().arrange(all, screen)
        assertEquals(VideoButton.PLAY, boxes.buttonAt(320f, 180f, 20f))
        assertEquals(VideoButton.LOCK, boxes.buttonAt(4f, 330f, 20f))
        assertNull(boxes.buttonAt(320f, 90f, 20f))
    }

    private val small = VideoButtonSpace(400f, 225f, seekHeight = 28f, compact = true)

    @Test
    fun smallPlayer_keepsItsUsualPlaces() {
        val boxes = VideoButtonLayout().arrange(CompactVideoButtons, small)
        assertEquals(CompactVideoButtons, boxes.keys)
        assertEquals(VideoButtonBox(4f, 4f, 40f), boxes[VideoButton.BACK])
        assertEquals(VideoButtonBox(356f, 4f, 40f), boxes[VideoButton.MORE])
        assertEquals(VideoButtonBox(176f, 88.5f, 48f), boxes[VideoButton.PLAY])
        assertEquals(VideoButtonBox(108f, 92.5f, 40f), boxes[VideoButton.PREVIOUS])
        assertEquals(VideoButtonBox(356f, 157f, 40f), boxes[VideoButton.FULLSCREEN])
        assertEquals(356f, compactTimeEnd(VideoButtonLayout(), boxes, small))
    }

    @Test
    fun smallPlayer_keepsMovedButtonsOffTheSeekBar() {
        for (y in 0..1000 step 20) {
            val layout = VideoButtonLayout().with(VideoButton.PLAY, VideoButtonLook(place = VideoButtonPlace(500, y)))
            val box = assertNotNull(layout.arrange(CompactVideoButtons, small)[VideoButton.PLAY])
            assertTrue(box.top >= 0f && box.bottom <= small.height - small.seekHeight, "$y: $box")
        }
    }
}
