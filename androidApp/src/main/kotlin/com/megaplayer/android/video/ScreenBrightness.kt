package com.megaplayer.android.video

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/*
 * The light of the screen as the eye sees it, against the value a window asks for. The curve is the one of the
 * brightness slider of Android (BrightnessUtils, hybrid log-gamma), so equal steps of a finger look equal.
 */

/** Above zero, because some screens may take a plain zero for "off". */
internal const val LOWEST_WINDOW_BRIGHTNESS = 0.001f

private const val R = 0.5f
private const val A = 0.17883277f
private const val B = 0.28466892f
private const val C = 0.55991073f

/** [perceived] is 0..1, the position of the slider; the result is never "off" and never "as the system likes". */
internal fun windowBrightness(perceived: Float): Float {
    val seen = perceived.coerceIn(0f, 1f)
    val light = if (seen <= R) (seen / R) * (seen / R) else exp((seen - C) / A) + B
    val part = (light / 12f).coerceIn(0f, 1f)
    return LOWEST_WINDOW_BRIGHTNESS + (1f - LOWEST_WINDOW_BRIGHTNESS) * part
}

internal fun perceivedBrightness(window: Float): Float {
    val part = ((window - LOWEST_WINDOW_BRIGHTNESS) / (1f - LOWEST_WINDOW_BRIGHTNESS)).coerceIn(0f, 1f)
    val light = part * 12f
    return (if (light <= 1f) sqrt(light) * R else A * ln(light - B) + C).coerceIn(0f, 1f)
}

/** The system keeps 1..255 for what a window calls 0..1. */
internal fun windowBrightnessOfSystem(setting: Int): Float = ((setting - 1) / 254f).coerceIn(0f, 1f)
