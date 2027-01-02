package com.megaplayer.android.video

import android.view.ViewGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.inVideoLevelZone
import kotlin.math.abs

internal enum class DragMode { None, Seek, Brightness, Volume }

/** The thirds of the picture: a double tap goes back, pauses, or goes forward. */
internal enum class TapZone(
    val direction: Int,
) {
    Back(-1),
    Middle(0),
    Forward(1),
}

internal fun tapZone(
    x: Float,
    width: Int,
): TapZone =
    when {
        x < width / 3f -> TapZone.Back
        x > width * 2 / 3f -> TapZone.Forward
        else -> TapZone.Middle
    }

/** The middle always answers when there is no [playButton] to stop the video with. */
internal fun Settings.takesDoubleTap(
    zone: TapZone,
    playButton: Boolean,
): Boolean = if (zone == TapZone.Middle) videoGestureDoubleTapPause || !playButton else videoGestureDoubleTapSeek

/**
 * What a drag from [start] by [moved] does; [DragMode.None] leaves it to whatever lies under the picture. Brightness and volume
 * answer only in their zones: [zoneWidth] percent of the picture at each side, [zoneHeight] percent around the middle.
 */
internal fun videoDragMode(
    moved: Offset,
    start: Offset,
    size: IntSize,
    seek: Boolean,
    brightness: Boolean,
    volume: Boolean,
    swapSides: Boolean,
    zoneWidth: Int,
    zoneHeight: Int,
): DragMode =
    when {
        abs(moved.x) > abs(moved.y) -> if (seek) DragMode.Seek else DragMode.None
        !inVideoLevelZone(start.x, start.y, size.width.toFloat(), size.height.toFloat(), zoneWidth, zoneHeight) -> DragMode.None
        (start.x < size.width / 2f) != swapSides -> if (brightness) DragMode.Brightness else DragMode.None
        else -> if (volume) DragMode.Volume else DragMode.None
    }

/** At a sensitivity of 100 the whole scale takes 80 % of the height. */
internal fun levelAfterDrag(
    start: Float,
    movedY: Float,
    height: Int,
    sensitivityPercent: Float,
): Float = (start - movedY / (height * 0.8f) * sensitivityPercent / 100f).coerceIn(0f, 1f)

/** A full-width swipe covers [spanSeconds], or the whole video if it is shorter. */
internal fun swipeSeekTarget(
    startMs: Long,
    movedX: Float,
    width: Int,
    spanSeconds: Int,
    durationMs: Long,
): Long {
    val duration = durationMs.takeIf { it > 0 }
    val span = minOf(spanSeconds * 1000L, duration ?: Long.MAX_VALUE)
    return (startMs + (movedX / width.coerceAtLeast(1) * span).toLong()).coerceIn(0L, duration ?: Long.MAX_VALUE)
}

/** Double taps one after another on the same side: each next one goes one step further. */
internal class SeekSeries {
    private var direction = 0
    private var steps = 0
    private var lastMs = 0L

    fun next(
        direction: Int,
        nowMs: Long,
        accumulate: Boolean,
    ): Int {
        steps = if (accumulate && direction == this.direction && nowMs - lastMs < SERIES_MS) steps + 1 else 1
        this.direction = direction
        lastMs = nowMs
        return steps
    }

    private companion object {
        const val SERIES_MS = 1_300L
    }
}

/** Whether the video ends up open after a finger let go at [progress] (0 is the bar, 1 the page). */
internal fun videoSheetOpens(
    expanded: Boolean,
    progress: Float,
    velocity: Float,
    mayMinimize: Boolean,
    mayExpand: Boolean,
): Boolean {
    val pulledOpen =
        when {
            velocity > SHEET_FLING -> false
            velocity < -SHEET_FLING -> true
            expanded -> progress > 0.75f
            else -> progress > 0.25f
        }
    return if (expanded) pulledOpen || !mayMinimize else pulledOpen && mayExpand
}

internal const val SHEET_FLING = 800f

/** The picture enlarged with two fingers. */
internal class VideoZoom {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var active by mutableStateOf(false)
        private set

    fun begin() {
        active = true
    }

    fun change(
        zoom: Float,
        pan: Offset,
        centroid: Offset,
        size: IntSize,
    ) {
        if (!zoom.isFinite() || zoom <= 0f) return
        val next = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        // The point between the fingers stays between them.
        val fromCenter = centroid - Offset(size.width / 2f, size.height / 2f)
        val moved = fromCenter - (fromCenter - offset) * (next / scale) + pan
        scale = next
        offset = moved.within(next, size)
    }

    fun end() {
        active = false
        if (scale < 1.05f) {
            scale = 1f
            offset = Offset.Zero
        }
    }

    private fun Offset.within(
        scale: Float,
        size: IntSize,
    ): Offset {
        val maxX = size.width * (scale - 1f) / 2f
        val maxY = size.height * (scale - 1f) / 2f
        return Offset(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY, maxY))
    }

    private companion object {
        const val MAX_ZOOM = 4f
    }
}

/** Only the picture grows: subtitles stay where they can be read. */
@UnstableApi
internal fun PlayerView.showZoom(zoom: VideoZoom) {
    val picture = videoSurfaceView ?: return
    if (zoom.scale != 1f) {
        clipChildren = false
        (picture.parent as? ViewGroup)?.clipChildren = false
    }
    picture.scaleX = zoom.scale
    picture.scaleY = zoom.scale
    picture.translationX = zoom.offset.x
    picture.translationY = zoom.offset.y
}

/**
 * Taps, double taps and holds. A tap where [takesDoubleTap] is false is reported at once instead of waiting for a second one.
 * [onHold] returns false when holding means nothing; otherwise [onHoldEnd] always follows, also when the gesture breaks off.
 */
internal suspend fun PointerInputScope.detectVideoTaps(
    takesDoubleTap: (Offset) -> Boolean,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
    onHold: () -> Boolean,
    onHoldEnd: () -> Unit,
) = awaitEachGesture {
    awaitFirstDown().consume()
    val first = awaitRelease(onHold, onHoldEnd) ?: return@awaitEachGesture
    if (!takesDoubleTap(first.position)) return@awaitEachGesture onTap()
    val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitSecondDown(first) }
    if (second == null) return@awaitEachGesture onTap()
    second.consume()
    if (!takesDoubleTap(second.position)) {
        onTap()
        if (awaitRelease(onHold, onHoldEnd) != null) onTap()
        return@awaitEachGesture
    }
    val release = awaitRelease(onHold, onHoldEnd)
    if (release != null) onDoubleTap(release.position)
}

/** Null when the finger was held or its movement went to something else. */
private suspend fun AwaitPointerEventScope.awaitRelease(
    onHold: () -> Boolean,
    onHoldEnd: () -> Unit,
): PointerInputChange? {
    val up =
        try {
            withTimeout(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
        } catch (_: PointerEventTimeoutCancellationException) {
            if (currentEvent.changes.count { it.pressed } == 1 && onHold()) {
                try {
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                } finally {
                    onHoldEnd()
                }
                return null
            }
            waitForUpOrCancellation()
        }
    return up?.also { it.consume() }
}

private suspend fun AwaitPointerEventScope.awaitSecondDown(firstUp: PointerInputChange): PointerInputChange {
    val earliest = firstUp.uptimeMillis + viewConfiguration.doubleTapMinTimeMillis
    var down: PointerInputChange
    do {
        down = awaitFirstDown()
    } while (down.uptimeMillis < earliest)
    return down
}

/**
 * A drag that [onStart] accepts by returning true; the rest is left untouched for others.
 * [onEnd] always follows an accepted one, with false when it was broken off.
 */
internal suspend fun PointerInputScope.detectVideoDrags(
    onStart: (start: Offset, moved: Offset) -> Boolean,
    onDrag: (total: Offset) -> Unit,
    onEnd: (completed: Boolean) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    var accepted: Boolean? = null
    var total = Offset.Zero
    val start =
        awaitTouchSlopOrCancellation(down.id) { change, overSlop ->
            // The first direction decides; bending the way later does not start another gesture.
            if (accepted == null) accepted = onStart(down.position, change.position - down.position)
            if (accepted == true) {
                change.consume()
                total = overSlop
            }
        }
    if (accepted != true) return@awaitEachGesture
    var completed = false
    try {
        if (start != null) {
            onDrag(total)
            completed =
                drag(start.id) { change ->
                    total += change.positionChange()
                    change.consume()
                    onDrag(total)
                }
        }
    } finally {
        onEnd(completed)
    }
}

/** Takes the touch over from the other gestures as soon as a second finger is down. */
internal suspend fun PointerInputScope.detectVideoPinch(
    enabled: () -> Boolean,
    zoom: VideoZoom,
) = awaitEachGesture {
    awaitFirstDown(requireUnconsumed = false)
    var pinching = false
    try {
        do {
            val event = awaitPointerEvent()
            val fingers = event.changes.count { it.pressed }
            if (!pinching && fingers >= 2 && enabled()) {
                pinching = true
                zoom.begin()
            }
            if (pinching) {
                if (fingers >= 2) {
                    zoom.change(event.calculateZoom(), event.calculatePan(), event.calculateCentroid(useCurrent = false), size)
                }
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    } finally {
        if (pinching) zoom.end()
    }
}

/** 2×, 1,5×, 1,25× */
internal fun speedLabel(speed: Float): String = speed.toString().removeSuffix(".0").replace('.', ',') + "×"
