package com.megaplayer.shared.ui

import com.megaplayer.shared.ui.components.stepTimerMinutes
import kotlin.test.Test
import kotlin.test.assertEquals

class SleepTimerStepTest {
    @Test
    fun stepsAreRound() {
        assertEquals(6, stepTimerMinutes(5, forward = true))
        assertEquals(10, stepTimerMinutes(9, forward = true))
        assertEquals(15, stepTimerMinutes(10, forward = true))
        assertEquals(20, stepTimerMinutes(17, forward = true))
        assertEquals(75, stepTimerMinutes(60, forward = true))
        assertEquals(60, stepTimerMinutes(75, forward = false))
        assertEquals(55, stepTimerMinutes(60, forward = false))
        assertEquals(15, stepTimerMinutes(17, forward = false))
        assertEquals(9, stepTimerMinutes(10, forward = false))
    }

    @Test
    fun stepsStayWithinADay() {
        assertEquals(1, stepTimerMinutes(1, forward = false))
        assertEquals(23 * 60 + 59, stepTimerMinutes(23 * 60 + 50, forward = true))
        assertEquals(23 * 60 + 45, stepTimerMinutes(23 * 60 + 59, forward = false))
    }
}
