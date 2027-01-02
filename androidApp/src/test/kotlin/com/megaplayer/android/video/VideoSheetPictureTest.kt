package com.megaplayer.android.video

import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoSheetPictureTest {
    @Test
    fun `the picture of the mini player has the shape of the video`() {
        assertEquals(Size(96f, 54f), fitInside(Size(200f, 54f), 16f / 9f))
        assertEquals(Size(27f, 48f), fitInside(Size(100f, 48f), 9f / 16f))
        assertEquals(Size(160f, 90f), fitInside(Size(160f, 120f), 16f / 9f))
    }
}
