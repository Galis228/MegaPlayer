package com.megaplayer.shared.ui.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import com.megaplayer.shared.settings.Settings

enum class HapticEvent {
    PRESS,
    TOGGLE_ON,
    TOGGLE_OFF,
    CONFIRM,
    REJECT,
    DRAG_START,
    DRAG_SNAP,
    LONG_PRESS,
    SEGMENT_TICK,
    DICE_ROLL,
}

/** Holding and dragging, as opposed to a plain tap. */
internal val HapticEvent.isGesture: Boolean
    get() =
        when (this) {
            HapticEvent.DRAG_START, HapticEvent.DRAG_SNAP, HapticEvent.LONG_PRESS, HapticEvent.SEGMENT_TICK -> true
            else -> false
        }

private fun hapticsEnabled(gesture: Boolean): Boolean =
    with(Settings.shared) { enableHapticFeedback && if (gesture) hapticsGestures else hapticsTaps }

class MegaPlayerHaptics(
    private val enabled: (gesture: Boolean) -> Boolean,
    private val platformFeedback: (HapticEvent) -> Unit,
) {
    fun perform(event: HapticEvent) {
        if (enabled(event.isGesture)) platformFeedback(event)
    }

    /** For a swipe or a drag that ends with an [event] which taps use as well. */
    fun performGesture(event: HapticEvent) {
        if (enabled(true)) platformFeedback(event)
    }

    fun toggle(checked: Boolean) = perform(if (checked) HapticEvent.TOGGLE_ON else HapticEvent.TOGGLE_OFF)
}

@Composable
fun rememberMegaPlayerHaptics(): MegaPlayerHaptics {
    val platformFeedback = rememberPlatformHaptics()
    return remember(platformFeedback) { MegaPlayerHaptics(::hapticsEnabled, platformFeedback) }
}

@Composable
internal expect fun rememberPlatformHaptics(): (HapticEvent) -> Unit

@Composable
fun MegaPlayerHapticsProvider(content: @Composable () -> Unit) {
    val haptics = rememberMegaPlayerHaptics()
    val feedback =
        remember(haptics) {
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    haptics.perform(hapticFeedbackType.toHapticEvent())
                }
            }
        }
    CompositionLocalProvider(LocalHapticFeedback provides feedback, content = content)
}

internal fun HapticFeedbackType.toHapticEvent(): HapticEvent =
    when (this) {
        HapticFeedbackType.LongPress -> HapticEvent.LONG_PRESS

        HapticFeedbackType.ToggleOn -> HapticEvent.TOGGLE_ON

        HapticFeedbackType.ToggleOff -> HapticEvent.TOGGLE_OFF

        HapticFeedbackType.Confirm -> HapticEvent.CONFIRM

        HapticFeedbackType.Reject -> HapticEvent.REJECT

        HapticFeedbackType.GestureThresholdActivate -> HapticEvent.DRAG_SNAP

        HapticFeedbackType.TextHandleMove,
        HapticFeedbackType.SegmentTick,
        HapticFeedbackType.SegmentFrequentTick,
        -> HapticEvent.SEGMENT_TICK

        else -> HapticEvent.PRESS
    }
