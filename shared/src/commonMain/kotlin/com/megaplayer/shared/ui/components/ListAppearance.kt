package com.megaplayer.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.findNearestAncestor
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.settings.ListAppearance
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.theme.AppMotionDurationScale
import com.megaplayer.shared.ui.theme.isMotionReduced
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The last items must not keep anyone waiting, however many fit on the screen. */
private const val LONGEST_STAGGER_MS = 240

/** Rows inside rows are laid out a frame or two after the list itself. */
private const val OPENING_FRAMES = 3

internal fun staggerDelayMillis(
    order: Int,
    stepMillis: Int,
): Int = (order * stepMillis).coerceIn(0, LONGEST_STAGGER_MS)

/** Remembers that the items of a page have made their entrance, so nothing moves again on a scroll or on the way back. */
class ListAppearanceState internal constructor(
    private var shown: Boolean = false,
) {
    private var count = 0
    internal val started: Boolean get() = shown || count > 0

    /** The place of a new item in the entrance, or null when the entrance is over. */
    internal fun claim(): Int? = if (shown) null else count++

    internal fun close() {
        shown = true
    }

    companion object {
        internal val Saver = Saver<ListAppearanceState, Boolean>({ it.started }, { ListAppearanceState(it) })
    }
}

/** Null where lists do not make an entrance: in menus, sheets and the player. */
val LocalListAppearance = staticCompositionLocalOf<ListAppearanceState?> { null }

@Composable
fun rememberListAppearance(vararg inputs: Any?): ListAppearanceState =
    rememberSaveable(*inputs, saver = ListAppearanceState.Saver) { ListAppearanceState() }

/** Lets an item of a page's list appear the way the settings say, once, when the page opens. */
fun Modifier.listAppearance(): Modifier = this then ListAppearanceElement

private data object ListAppearanceElement : ModifierNodeElement<ListAppearanceNode>() {
    override fun create() = ListAppearanceNode()

    override fun update(node: ListAppearanceNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "listAppearance"
    }
}

private class ListAppearanceNode :
    Modifier.Node(),
    LayoutModifierNode,
    TraversableNode,
    CompositionLocalConsumerModifierNode {
    override val traverseKey: Any get() = ListAppearanceElement
    private val progress = Animatable(0f)
    private var appearing by mutableStateOf(false)
    private var rises = false

    override fun onAttach() {
        val style = Settings.shared.listAppearance
        if (style == ListAppearance.NONE || isMotionReduced()) return
        val state = currentValueOf(LocalListAppearance) ?: return
        // A card inside a row that appears already moves with the row.
        if (findNearestAncestor() != null) return
        val order = state.claim() ?: return
        if (order == 0) {
            coroutineScope.launch {
                try {
                    repeat(OPENING_FRAMES) { withFrameNanos { } }
                } finally {
                    state.close()
                }
            }
        }
        rises = style != ListAppearance.FADE
        val wait = if (style == ListAppearance.CASCADE) staggerDelayMillis(order, Settings.shared.listStaggerMs) else 0
        appearing = true
        coroutineScope.launch {
            progress.snapTo(0f)
            delay((wait * AppMotionDurationScale.scaleFactor).toLong())
            progress.animateTo(1f, spring(1f, 420f, 0.002f))
            appearing = false
        }
    }

    // Taken away halfway, the item comes back in its place.
    override fun onDetach() {
        appearing = false
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val child = measurable.measure(constraints)
        val density: Density = this
        return layout(child.width, child.height) {
            if (appearing) {
                child.placeWithLayer(0, 0) {
                    val shown = progress.value
                    alpha = shown.coerceIn(0f, 1f)
                    if (rises) translationY = (1f - shown) * with(density) { 28.dp.toPx() }
                }
            } else {
                child.place(0, 0)
            }
        }
    }
}
