package com.megaplayer.shared.ui.theme

import com.megaplayer.shared.settings.PressEffect
import com.megaplayer.shared.settings.ReduceMotionMode
import com.megaplayer.shared.ui.components.pressStyle
import com.megaplayer.shared.ui.components.scale
import com.megaplayer.shared.ui.components.staggerDelayMillis
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AppMotionTest {
    @Test
    fun speedShortensAnimations() {
        assertEquals(0.5f, motionDurationScale(ReduceMotionMode.SYSTEM, systemScale = 1f, speed = 2f))
        assertEquals(3f, motionDurationScale(ReduceMotionMode.SYSTEM, systemScale = 1.5f, speed = 0.5f))
    }

    @Test
    fun removedSystemAnimationsStopMotionUnlessOverridden() {
        assertEquals(0f, motionDurationScale(ReduceMotionMode.SYSTEM, systemScale = 0f, speed = 1f))
        assertEquals(1f, motionDurationScale(ReduceMotionMode.NEVER, systemScale = 0f, speed = 1f))
        assertEquals(0f, motionDurationScale(ReduceMotionMode.ALWAYS, systemScale = 1f, speed = 1f))
    }

    @Test
    fun onlyShrinkingEffectsChangeTheSize() {
        assertNull(pressStyle(PressEffect.NONE, 95))
        assertNull(pressStyle(PressEffect.RIPPLE, 95))
        assertNull(pressStyle(PressEffect.SCALE, 100))
        assertNotNull(pressStyle(PressEffect.BOUNCE, 100))
    }

    @Test
    fun wideControlsShrinkByALimitedDistance() {
        val style = assertNotNull(pressStyle(PressEffect.SCALE, 90))
        assertEquals(0.9f, style.scale(pressed = 1f, width = 100f, widestShrink = 24f), 0.001f)
        assertEquals(0.976f, style.scale(pressed = 1f, width = 1000f, widestShrink = 24f), 0.001f)
        assertEquals(1f, style.scale(pressed = 0f, width = 1000f, widestShrink = 24f))
    }

    @Test
    fun staggerStaysShortInLongLists() {
        assertEquals(60, staggerDelayMillis(order = 2, stepMillis = 30))
        assertEquals(240, staggerDelayMillis(order = 50, stepMillis = 30))
    }
}
