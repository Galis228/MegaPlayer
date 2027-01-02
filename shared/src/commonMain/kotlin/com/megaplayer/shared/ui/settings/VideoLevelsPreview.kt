package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.video_levels_preview
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VideoLevelZoneHeights
import com.megaplayer.shared.settings.VideoLevelZoneWidths
import com.megaplayer.shared.settings.inVideoLevelZone
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.video.PlacedVideoLevelHud
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

internal const val ZONE_STEP = 5

@Stable
private class SampleLevels {
    var brightness by mutableFloatStateOf(0.7f)
    var volume by mutableFloatStateOf(0.4f)
    var showsBrightness by mutableStateOf(true)
}

/** The picture with its two zones. Their inner edges can be pulled, and inside they answer as in the player. */
@Composable
internal fun VideoLevelsPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val levels = remember { SampleLevels() }
    val description = stringResource(Res.string.video_levels_preview)
    SampleVideoScreen(modifier.clearAndSetSemantics { contentDescription = description }) { scale ->
        val currentScale by rememberUpdatedState(scale)
        val haptics = rememberMegaPlayerHaptics()
        val widthPercent = settings.videoLevelZoneWidthPercent.coerceIn(VideoLevelZoneWidths)
        val heightPercent = settings.videoLevelZoneHeightPercent.coerceIn(VideoLevelZoneHeights)
        val brightnessLeft = !settings.videoGestureSwapSides
        val color = MaterialTheme.colorScheme.primaryContainer
        Canvas(Modifier.matchParentSize()) {
            val zone = Size(size.width * widthPercent / 100f, size.height * heightPercent / 100f)
            val top = (size.height - zone.height) / 2
            listOf(true, false).forEach { left ->
                val on = if (left == brightnessLeft) settings.videoGestureBrightness else settings.videoGestureVolume
                val corner = Offset(if (left) 0f else size.width - zone.width, top)
                val round = CornerRadius(16.dp.toPx())
                val strength = if (on) 1f else 0.25f
                drawRoundRect(color.copy(alpha = 0.35f * strength), corner, zone, round)
                drawRoundRect(color.copy(alpha = strength), corner, zone, round, style = Stroke(2.dp.toPx() / scale))
                // The handles show what can be pulled.
                val thick = 5.dp.toPx() / scale
                val long = minOf(zone.width * 0.5f, 28.dp.toPx() / scale)
                val inner = if (left) zone.width else size.width - zone.width
                drawRoundRect(
                    color.copy(alpha = strength),
                    Offset(inner - thick / 2, (size.height - long) / 2),
                    Size(thick, long),
                    CornerRadius(thick / 2),
                )
                listOf(top, top + zone.height).forEach { y ->
                    drawRoundRect(
                        color.copy(alpha = strength),
                        Offset(corner.x + (zone.width - long) / 2, (y - thick / 2).coerceIn(0f, size.height - thick)),
                        Size(long, thick),
                        CornerRadius(thick / 2),
                    )
                }
            }
        }
        listOf(true, false).forEach { left ->
            val brightness = left == brightnessLeft
            val on = if (brightness) settings.videoGestureBrightness else settings.videoGestureVolume
            val share = widthPercent / 100f
            Icon(
                if (brightness) GestureIcons.Sun else MegaPlayerIcons.AutoMirrored.Filled.VolumeUp,
                contentDescription = null,
                tint = Color.White,
                modifier =
                    Modifier
                        .align(if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                        .layout { measurable, constraints ->
                            val icon = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                            val zone = (constraints.maxWidth * share).roundToInt()
                            layout(zone, icon.height) { icon.place((zone - icon.width) / 2, 0) }
                        }.graphicsLayer { alpha = if (on) 1f else 0.35f }
                        .size(32.dp),
            )
        }
        PlacedVideoLevelHud(
            brightness = levels.showsBrightness,
            value = if (levels.showsBrightness) levels.brightness else levels.volume,
            left = levels.showsBrightness == brightnessLeft,
            top = 16.dp,
            modifier = Modifier.matchParentSize(),
        )
        // Above the rest, which would take the touches.
        Box(
            Modifier.matchParentSize().pointerInput(levels) {
                pullZones(settings, levels, reach = { 18.dp.toPx() / currentScale }) { haptics.perform(HapticEvent.SEGMENT_TICK) }
            },
        )
    }
}

private enum class Pulled { WIDTH, HEIGHT, LEVEL }

private suspend fun PointerInputScope.pullZones(
    settings: Settings,
    levels: SampleLevels,
    reach: () -> Float,
    onStep: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown()
    val at = down.position
    val left = at.x < size.width / 2
    val zoneWidth = size.width * settings.videoLevelZoneWidthPercent / 100f
    val zoneHeight = size.height * settings.videoLevelZoneHeightPercent / 100f
    val fromEdge = if (left) at.x else size.width - at.x
    val fromMiddle = abs(at.y - size.height / 2f)
    val pulled =
        when {
            abs(fromEdge - zoneWidth) < reach() && fromMiddle < zoneHeight / 2 -> {
                Pulled.WIDTH
            }

            abs(fromMiddle - zoneHeight / 2) < reach() && fromEdge < zoneWidth -> {
                Pulled.HEIGHT
            }

            inVideoLevelZone(
                at.x,
                at.y,
                size.width.toFloat(),
                size.height.toFloat(),
                settings.videoLevelZoneWidthPercent,
                settings.videoLevelZoneHeightPercent,
            ) -> {
                Pulled.LEVEL
            }

            // Elsewhere the finger scrolls the page.
            else -> {
                return@awaitEachGesture
            }
        }
    down.consume()
    val brightness = left != settings.videoGestureSwapSides
    val on = if (brightness) settings.videoGestureBrightness else settings.videoGestureVolume
    val start = if (brightness) levels.brightness else levels.volume
    if (on) levels.showsBrightness = brightness
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
        change.consume()
        if (!change.pressed) break
        when (pulled) {
            Pulled.WIDTH -> {
                val x = if (left) change.position.x else size.width - change.position.x
                val percent = zonePercent(x / size.width, VideoLevelZoneWidths)
                if (percent != settings.videoLevelZoneWidthPercent) {
                    settings.videoLevelZoneWidthPercent = percent
                    onStep()
                }
            }

            Pulled.HEIGHT -> {
                val percent = zonePercent(abs(change.position.y - size.height / 2f) * 2 / size.height, VideoLevelZoneHeights)
                if (percent != settings.videoLevelZoneHeightPercent) {
                    settings.videoLevelZoneHeightPercent = percent
                    onStep()
                }
            }

            Pulled.LEVEL -> {
                val moved = (change.position.y - at.y) / (size.height * 0.8f) * settings.videoGestureVerticalSensitivity / 100f
                val level = (start - moved).coerceIn(0f, 1f)
                if (on && brightness) levels.brightness = level
                if (on && !brightness) levels.volume = level
            }
        }
    }
}

private fun zonePercent(
    share: Float,
    range: IntRange,
): Int = ((share * 100 / ZONE_STEP).roundToInt() * ZONE_STEP).coerceIn(range)
