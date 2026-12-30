package com.megaplayer.android.youtube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.megaplayer.android.video.detectVideoTaps
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlin.math.roundToInt

/**
 * What a finger does on a short. [onHold] returns false when there is nothing to speed up; otherwise [onHoldEnd] always follows.
 */
@Composable
internal fun Modifier.shortGestures(
    label: String,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
    onHold: () -> Boolean,
    onHoldEnd: () -> Unit,
): Modifier {
    val settings = Settings.shared
    if (!settings.shortsDoubleTapLike && !settings.shortsLongPressSpeed) {
        return clickable(interactionSource = null, indication = null, onClickLabel = label, onClick = onTap)
    }
    val tap by rememberUpdatedState(onTap)
    val doubleTap by rememberUpdatedState(onDoubleTap)
    val hold by rememberUpdatedState(onHold)
    val holdEnd by rememberUpdatedState(onHoldEnd)
    return semantics {
        onClick(label) {
            tap()
            true
        }
    }.pointerInput(Unit) {
        detectVideoTaps(
            takesDoubleTap = { settings.shortsDoubleTapLike },
            onTap = { tap() },
            onDoubleTap = { doubleTap(it) },
            onHold = { settings.shortsLongPressSpeed && hold() },
            onHoldEnd = { holdEnd() },
        )
    }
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
