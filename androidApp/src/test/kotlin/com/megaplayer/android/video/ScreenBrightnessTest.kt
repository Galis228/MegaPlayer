package com.megaplayer.android.video

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenBrightnessTest {
    private val percents = (0..100).map { it / 100f }

    @Test
    fun bothEndsAreReached() {
        assertEquals(LOWEST_WINDOW_BRIGHTNESS, windowBrightness(0f), 0f)
        assertTrue(windowBrightness(0f) > 0f)
        assertEquals(1f, windowBrightness(1f), 0.0001f)
        assertEquals(LOWEST_WINDOW_BRIGHTNESS, windowBrightness(-1f), 0f)
        assertTrue(windowBrightness(2f) <= 1f)
        assertEquals(0f, perceivedBrightness(0f), 0f)
        assertEquals(1f, perceivedBrightness(1f), 0.0001f)
    }

    @Test
    fun everyPercentComesBack() {
        percents.forEach { assertEquals(it, perceivedBrightness(windowBrightness(it)), 0.001f) }
    }

    @Test
    fun morePercentIsAlwaysMoreLight() {
        percents.map(::windowBrightness).zipWithNext { darker, lighter -> assertTrue(lighter > darker) }
    }

    /** Half of the slider of Android is a twelfth of the light. */
    @Test
    fun theMiddleIsTheMiddleOfTheSlider() {
        assertEquals(1f / 12f, windowBrightness(0.5f), 0.002f)
        assertEquals(0.5f, perceivedBrightness(windowBrightnessOfSystem(22)), 0.01f)
    }

    @Test
    fun systemValuesFillTheWholeRange() {
        assertEquals(0f, windowBrightnessOfSystem(0), 0f)
        assertEquals(0f, windowBrightnessOfSystem(1), 0f)
        assertEquals(1f, windowBrightnessOfSystem(255), 0f)
        assertEquals(1f, windowBrightnessOfSystem(4_095), 0f)
    }

    @Test
    fun aSwipeOverMostOfTheHeightCoversEverything() {
        assertEquals(1f, levelAfterDrag(0f, -800f, 1000, 100f), 0.0001f)
        assertEquals(0f, levelAfterDrag(1f, 800f, 1000, 100f), 0.0001f)
        assertEquals(0.5f, levelAfterDrag(0f, -800f, 1000, 50f), 0.0001f)
    }
}
