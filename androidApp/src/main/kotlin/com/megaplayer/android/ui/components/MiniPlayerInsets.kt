package com.megaplayer.android.ui.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal data class MiniPlayerInsets(
    val bottomOffset: Dp,
    val contentBottomInset: Dp,
)

internal fun calculateNavigationContentInset(
    availableHeight: Dp,
    navigationContentHeight: Dp,
): Dp = (availableHeight - navigationContentHeight).coerceAtLeast(0.dp)

internal fun calculateMiniPlayerInsets(
    systemBottomInset: Dp,
    navigationBottomInset: Dp,
    navigationConsumesSpace: Boolean,
    playerHeight: Dp,
    navigationSpacing: Dp,
): MiniPlayerInsets {
    val bottomOffset = maxOf(systemBottomInset, navigationBottomInset + navigationSpacing)
    val consumedInset = if (navigationConsumesSpace) navigationBottomInset else 0.dp
    return MiniPlayerInsets(
        bottomOffset = bottomOffset,
        contentBottomInset = (playerHeight + bottomOffset - consumedInset).coerceAtLeast(0.dp),
    )
}

/**
 * How far a mini player with this [margin] stands from the bottom of the screen where no navigation bar is below it.
 * The thin line for gestures leaves enough room by itself, the three buttons of Android do not.
 */
internal fun miniPlayerBottomGap(
    systemBottomInset: Dp,
    margin: Dp,
): Dp = if (systemBottomInset > GestureLineInset) systemBottomInset + margin else maxOf(systemBottomInset, margin)

private val GestureLineInset = 32.dp
