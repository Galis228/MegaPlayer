package com.megaplayer.android.video

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.megaplayer.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoGesturesTest {
    private fun mode(
        moved: Offset,
        startX: Float = 100f,
        startY: Float = 250f,
        seek: Boolean = true,
        brightness: Boolean = true,
        volume: Boolean = true,
        swap: Boolean = false,
    ) = videoDragMode(moved, Offset(startX, startY), IntSize(1000, 500), seek, brightness, volume, swap, zoneWidth = 20, zoneHeight = 70)

    @Test
    fun picture_hasThreeTapZones() {
        assertEquals(TapZone.Back, tapZone(299f, 900))
        assertEquals(TapZone.Middle, tapZone(450f, 900))
        assertEquals(TapZone.Forward, tapZone(601f, 900))
    }

    @Test
    fun middle_alwaysPausesWithoutAPlayButton() {
        val settings = Settings(MapSettings())
        settings.videoGestureDoubleTapPause = false
        assertFalse(settings.takesDoubleTap(TapZone.Middle, playButton = true))
        assertTrue(settings.takesDoubleTap(TapZone.Middle, playButton = false))
    }

    @Test
    fun drag_followsSideAndDirection() {
        assertEquals(DragMode.Seek, mode(Offset(30f, 10f)))
        assertEquals(DragMode.Brightness, mode(Offset(5f, 30f)))
        assertEquals(DragMode.Volume, mode(Offset(5f, 30f), startX = 900f))
        assertEquals(DragMode.Volume, mode(Offset(5f, 30f), swap = true))
        assertEquals(DragMode.Brightness, mode(Offset(5f, 30f), startX = 900f, swap = true))
    }

    @Test
    fun disabledDrag_isLeftAlone() {
        assertEquals(DragMode.None, mode(Offset(30f, 0f), seek = false))
        assertEquals(DragMode.None, mode(Offset(0f, 30f), brightness = false))
        assertEquals(DragMode.None, mode(Offset(0f, 30f), startX = 900f, volume = false))
    }

    @Test
    fun levels_changeOnlyInTheirZones() {
        assertEquals(DragMode.Brightness, mode(Offset(5f, 30f), startX = 200f))
        assertEquals(DragMode.None, mode(Offset(5f, 30f), startX = 201f))
        assertEquals(DragMode.None, mode(Offset(5f, 30f), startX = 799f))
        assertEquals(DragMode.None, mode(Offset(5f, 30f), startY = 74f))
        assertEquals(DragMode.None, mode(Offset(5f, 30f), startY = 426f))
        assertEquals(DragMode.Seek, mode(Offset(30f, 5f), startX = 500f, startY = 10f))
    }

    @Test
    fun level_dependsOnSensitivity() {
        assertEquals(0.75f, levelAfterDrag(0.5f, -200f, 1000, 100f), 0.001f)
        assertEquals(1f, levelAfterDrag(0.5f, -200f, 1000, 200f), 0.001f)
        assertEquals(0f, levelAfterDrag(0.1f, 900f, 1000, 100f), 0.001f)
    }

    @Test
    fun swipeSeek_coversTheSpanAndStaysInTheVideo() {
        assertEquals(145_000L, swipeSeekTarget(100_000L, 500f, 1000, 90, 600_000L))
        assertEquals(0L, swipeSeekTarget(10_000L, -1000f, 1000, 90, 600_000L))
        assertEquals(30_000L, swipeSeekTarget(0L, 1000f, 1000, 90, 30_000L))
        assertEquals(90_000L, swipeSeekTarget(0L, 1000f, 1000, 90, 0L))
    }

    @Test
    fun series_growsOnlyWhileItLasts() {
        val series = SeekSeries()
        assertEquals(1, series.next(1, 1_000, accumulate = true))
        assertEquals(2, series.next(1, 2_000, accumulate = true))
        assertEquals(1, series.next(-1, 2_500, accumulate = true))
        assertEquals(1, series.next(-1, 9_000, accumulate = true))
        assertEquals(1, series.next(-1, 9_100, accumulate = false))
    }

    @Test
    fun sheet_neverEndsHalfway() {
        assertTrue(videoSheetOpens(false, 0.3f, 0f, mayMinimize = true, mayExpand = true))
        assertFalse(videoSheetOpens(false, 0.3f, 0f, mayMinimize = true, mayExpand = false))
        assertFalse(videoSheetOpens(true, 0.7f, 0f, mayMinimize = true, mayExpand = true))
        assertTrue(videoSheetOpens(true, 0.7f, 900f, mayMinimize = false, mayExpand = true))
        assertTrue(videoSheetOpens(true, 0.2f, -900f, mayMinimize = true, mayExpand = false))
    }

    @Test
    fun zoom_staysInsideThePictureAndSnapsBack() {
        val size = IntSize(1000, 500)
        val zoom = VideoZoom()
        zoom.begin()
        zoom.change(2f, Offset(5_000f, 0f), Offset(500f, 250f), size)
        assertEquals(2f, zoom.scale, 0.001f)
        assertEquals(500f, zoom.offset.x, 0.001f)
        zoom.change(0.1f, Offset.Zero, Offset(500f, 250f), size)
        zoom.end()
        assertEquals(1f, zoom.scale, 0.001f)
        assertEquals(Offset.Zero, zoom.offset)
    }

    @Test
    fun speed_isShortAndRussian() {
        assertEquals("2×", speedLabel(2f))
        assertEquals("1,25×", speedLabel(1.25f))
    }
}
