package com.megaplayer.android.youtube

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.megaplayer.android.video.SeekSeries
import com.megaplayer.android.video.TapZone
import com.megaplayer.android.video.detectVideoTaps
import com.megaplayer.android.video.tapZone
import com.megaplayer.shared.settings.SHORTS_SEEK_SECONDS
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * What a finger does on a short. [onHold] returns false when there is nothing to speed up; otherwise [onHoldEnd] always follows.
 */
@Composable
internal fun Modifier.shortGestures(
    label: String,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
    /** A double tap at a side: -1 for the left one and 1 for the right one. */
    onSeek: (direction: Int) -> Unit,
    onHold: () -> Boolean,
    onHoldEnd: () -> Unit,
): Modifier {
    val settings = Settings.shared
    if (!settings.shortsDoubleTapSeek && !settings.shortsDoubleTapLike && !settings.shortsLongPressSpeed) {
        return clickable(interactionSource = null, indication = null, onClickLabel = label, onClick = onTap)
    }
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val seek by rememberUpdatedState(onSeek)
    val hold by rememberUpdatedState(onHold)
    val holdEnd by rememberUpdatedState(onHoldEnd)
    return semantics {
        onClick(label) {
            tap()
            true
        }
    }.pointerInput(Unit) {
        detectVideoTaps(
            takesDoubleTap = {
                if (tapZone(it.x, size.width) == TapZone.Middle) settings.shortsDoubleTapLike else settings.shortsDoubleTapSeek
            },
            onTap = { tap() },
            onDoubleTap = {
                val side = tapZone(it.x, size.width).direction
                if (side == 0) doubleTap(it) else seek(side)
            },
            onHold = { settings.shortsLongPressSpeed && hold() },
            onHoldEnd = { holdEnd() },
        )
    }
}

/** The seconds that the double taps at one side have gone together. */
@Stable
internal class ShortsSeekFlash {
    private val series = SeekSeries()

    /** The seconds, negative to the left, and the number of the tap. */
    var shown by mutableStateOf<Pair<Int, Int>?>(null)
        private set

    fun next(direction: Int) {
        val steps = series.next(direction, SystemClock.uptimeMillis(), accumulate = true)
        shown = direction * steps * SHORTS_SEEK_SECONDS to (shown?.second ?: 0) + 1
    }

    fun gone() {
        shown = null
    }
}

@Composable
internal fun BoxScope.ShortsSeekFlashOverlay(flash: ShortsSeekFlash) {
    val (seconds, turn) = flash.shown ?: return
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(turn) {
        alpha.snapTo(1f)
        delay(500)
        alpha.animateTo(0f, tween(250))
        flash.gone()
    }
    Text(
        if (seconds < 0) "−${-seconds} с" else "+$seconds с",
        color = Color.White,
        style = MaterialTheme.typography.titleMedium,
        modifier =
            Modifier
                .align(if (seconds < 0) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                .padding(horizontal = 32.dp)
                .graphicsLayer { this.alpha = alpha.value }
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** The heart that answers a double tap. */
@Stable
internal class LikeHeart {
    var place by mutableStateOf<Pair<Offset, Long>?>(null)
        private set

    fun show(at: Offset) {
        place = at to (place?.second ?: 0L) + 1
    }

    fun gone() {
        place = null
    }
}

@Composable
internal fun LikeHeartOverlay(heart: LikeHeart) {
    val (at, turn) = heart.place ?: return
    val scale = remember(turn) { Animatable(0.4f) }
    val alpha = remember(turn) { Animatable(1f) }
    LaunchedEffect(turn) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        alpha.animateTo(0f, tween(250))
        heart.gone()
    }
    Icon(
        MegaPlayerIcons.Filled.Favorite,
        contentDescription = null,
        tint = Color.White,
        modifier =
            Modifier
                .offset { IntOffset((at.x - HeartSize.toPx() / 2).roundToInt(), (at.y - HeartSize.toPx() / 2).roundToInt()) }
                .size(HeartSize)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                },
    )
}

private val HeartSize = 104.dp
