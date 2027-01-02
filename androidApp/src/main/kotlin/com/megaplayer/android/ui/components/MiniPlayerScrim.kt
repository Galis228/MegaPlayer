package com.megaplayer.android.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/**
 * Hides the list below a mini player that stands off the edge: it fades out along the card and is gone under it.
 * [startPadding] is the navigation at the side, [navigationInset] the one at the bottom.
 */
internal fun Modifier.miniPlayerScrim(
    color: Color,
    sides: WindowInsets,
    startPadding: () -> Dp,
    navigationInset: Dp,
    cardBottom: () -> Dp,
    cardHeight: Dp,
    cardMargin: Dp,
    cardCorner: Dp,
    seeThrough: Boolean,
): Modifier =
    drawBehind {
        val leftToRight = layoutDirection == LayoutDirection.Ltr
        val padding = startPadding().toPx()
        val left = sides.getLeft(this, layoutDirection) + if (leftToRight) padding else 0f
        val right = size.width - sides.getRight(this, layoutDirection) - if (leftToRight) 0f else padding
        val bottom = size.height - navigationInset.toPx()
        val cardEnd = size.height - cardBottom().toPx()
        val cardTop = cardEnd - cardHeight.toPx()
        if (right <= left || bottom <= cardTop) return@drawBehind

        fun fade() =
            drawRect(
                Brush.verticalGradient(0f to color.copy(alpha = 0f), 1f to color, startY = cardTop, endY = cardEnd),
                Offset(left, cardTop),
                Size(right - left, bottom - cardTop),
            )
        if (!seeThrough) return@drawBehind fade()
        // The list has to show through the card itself.
        val margin = cardMargin.toPx()
        val card = Rect(left + margin, cardTop, right - margin, cardEnd)
        val hole = Path().apply { addRoundRect(RoundRect(card, CornerRadius(cardCorner.toPx()))) }
        clipPath(hole, ClipOp.Difference) { fade() }
    }
