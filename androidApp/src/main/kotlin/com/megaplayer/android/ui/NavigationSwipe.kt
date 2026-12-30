package com.megaplayer.android.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.shared.ui.navigation.Screen
import kotlin.math.abs

internal data class SwipeTarget(
    val section: AppSection,
    val tab: Screen,
)

/** Where a swipe leads: over the tabs of the open part first, then to the next part. Null when there is nothing there. */
internal fun swipeTarget(
    section: AppSection,
    tab: Screen,
    forward: Boolean,
    betweenTabs: Boolean,
    betweenSections: Boolean,
    sections: List<AppSection>,
    startTab: (AppSection) -> Screen,
): SwipeTarget? {
    val step = if (forward) 1 else -1
    val tabs = section.tabs
    if (betweenTabs && tab in tabs) tabs.getOrNull(tabs.indexOf(tab) + step)?.let { return SwipeTarget(section, it) }
    if (!betweenSections) return null
    val next = sections.getOrNull(sections.indexOf(section) + step)?.takeIf { section in sections } ?: return null
    // Going back over the tabs enters the part from its end.
    val entered =
        when {
            !betweenTabs -> startTab(next)
            forward -> next.tabs.firstOrNull()
            else -> next.tabs.lastOrNull()
        }
    return SwipeTarget(next, entered ?: Screen.Home)
}

private val AppSection.tabs: List<Screen>
    get() =
        when (this) {
            AppSection.Music -> musicNavigationItems
            AppSection.YouTube -> youTubeNavigationItems
            AppSection.Shorts -> emptyList()
        }

/** Reports a sideways swipe that nothing on the page wanted. */
@Composable
internal fun Modifier.navigationSwipe(
    enabled: Boolean,
    onSwipe: (forward: Boolean) -> Unit,
): Modifier {
    val swiped by rememberUpdatedState(onSwipe)
    val layoutDirection = LocalLayoutDirection.current
    val edges = WindowInsets.systemGestures
    if (!enabled) return this
    return pointerInput(layoutDirection, edges) {
        detectPageSwipes(edges, layoutDirection) { toTheLeft -> swiped(toTheLeft == (layoutDirection == LayoutDirection.Ltr)) }
    }
}

private suspend fun PointerInputScope.detectPageSwipes(
    edges: WindowInsets,
    layoutDirection: LayoutDirection,
    onSwipe: (toTheLeft: Boolean) -> Unit,
) = awaitEachGesture {
    // Cards take the press for themselves, but not the movement.
    val down = awaitFirstDown(requireUnconsumed = false)
    // The edges belong to the system back gesture.
    val x = down.position.x
    if (x < edges.getLeft(this, layoutDirection) || x > size.width - edges.getRight(this, layoutDirection)) return@awaitEachGesture
    val velocity = VelocityTracker()
    velocity.addPointerInputChange(down)
    var moved = Offset.Zero
    var taken = false
    while (true) {
        // Rows, pagers and sliders inside get the movement first; once it is taken they no longer do.
        val event = awaitPointerEvent(if (taken) PointerEventPass.Initial else PointerEventPass.Main)
        val change = event.changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        if (event.changes.size > 1 || change.isConsumed) return@awaitEachGesture
        velocity.addPointerInputChange(change)
        moved = change.position - down.position
        if (!change.pressed) break
        if (!taken) {
            if (abs(moved.y) > viewConfiguration.touchSlop && abs(moved.y) * 2 >= abs(moved.x)) return@awaitEachGesture
            taken = abs(moved.x) > viewConfiguration.touchSlop * 1.5f && abs(moved.x) > abs(moved.y) * 2
        }
        if (taken) change.consume()
    }
    if (!taken) return@awaitEachGesture
    currentEvent.changes.forEach { it.consume() }
    val speed = velocity.calculateVelocity().x
    val flung = abs(speed) > 700.dp.toPx() && (speed < 0f) == (moved.x < 0f)
    // Dragged back before letting go means the page should stay.
    val returned = abs(speed) > 700.dp.toPx() && !flung
    if (!returned && (flung || abs(moved.x) > 96.dp.toPx())) onSwipe(moved.x < 0f)
}
