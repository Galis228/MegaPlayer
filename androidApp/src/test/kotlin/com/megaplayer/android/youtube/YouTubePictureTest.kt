package com.megaplayer.android.youtube

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubePictureTest {
    @Test
    fun `a picture is named by the frame it fits into`() {
        assertEquals(720, qualityStep(720, 1280))
        assertEquals(720, qualityStep(640, 1280))
        assertEquals(1080, qualityStep(804, 1920))
        assertEquals(720, qualityStep(1280, 720))
        assertEquals(480, qualityStep(854, 480))
        assertEquals(480, qualityStep(480, 640))
        assertEquals(1080, qualityStep(1080, 1080))
        assertEquals(1080, qualityStep(1088, 1920))
    }

    @Test
    fun `without the width the usual heights stay and the others go up to a step`() {
        assertEquals(360, qualityStep(360))
        assertEquals(720, qualityStep(640))
        assertEquals(1080, qualityStep(804))
        assertEquals(1080, qualityStep(1920))
    }

    @Test
    fun `the other pictures have the shape of the played one`() {
        val wide = PictureSizes(listOf(128, 214, 320, 428, 640, 960), width = 1280, height = 640)
        assertEquals(listOf(1080, 720, 480, 360, 240, 144), wide.steps)
        assertEquals(720, wide.current)
        assertEquals(640, wide.heightWithin(720))
        assertEquals(128, wide.heightWithin(100))
    }

    @Test
    fun `a limit for a tall picture is told by its width`() {
        val tall = PictureSizes(listOf(256, 640, 1280, 1920), width = 360, height = 640)
        assertEquals(listOf(1080, 720, 360, 144), tall.steps)
        assertEquals(1280, tall.heightWithin(720))
        assertEquals(640, tall.heightWithin(480))
        assertEquals(1280, tallHeight(720))
    }

    @Test
    fun `one quality is listed once`() {
        assertEquals(listOf(720), PictureSizes(listOf(720, 716), width = 1280, height = 720).steps)
    }
}
