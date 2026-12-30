package com.megaplayer.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.megaplayer.shared.settings.PressEffect
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.theme.isMotionReduced
import com.megaplayer.shared.ui.theme.rememberAppMotionScheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far a press shrinks a control and whether it springs back past its size. */
internal data class PressStyle(
    val depth: Float,
    val bounces: Boolean,
)

/** Null when a press does not change the size. */
internal fun pressStyle(
    effect: PressEffect,
    scalePercent: Int,
): PressStyle? {
    val depth = (100 - scalePercent.coerceIn(90, 100)) / 100f
    return when (effect) {
        PressEffect.SCALE -> PressStyle(depth, bounces = false).takeIf { depth > 0f }
        PressEffect.BOUNCE -> PressStyle(depth + 0.05f, bounces = true)
        PressEffect.NONE, PressEffect.RIPPLE -> null
    }
}

/** A wide row would move much further at its ends than a button does, so its shrinking has a limit in pixels. */
internal fun PressStyle.scale(
    pressed: Float,
    width: Float,
    widestShrink: Float,
): Float = 1f - minOf(depth, if (width > 0f) widestShrink / width else depth) * pressed

private val WidestShrink = 24.dp
private const val PRESS_MS = 110

/** A finger that starts to scroll must not make the list flinch. */
private const val PRESS_DELAY_MS = 60L

@Composable
internal fun currentPressStyle(): PressStyle? =
    if (isMotionReduced()) null else pressStyle(Settings.shared.pressEffect, Settings.shared.pressScalePercent)

/** Gives every clickable below the chosen response to a press. Material controls need [pressEffect] as well. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PressFeedbackProvider(content: @Composable () -> Unit) {
    val style = currentPressStyle()
    val indication = remember(style) { if (style == null) ripple() else PressIndication(style) }
    val configuration = if (Settings.shared.pressEffect == PressEffect.NONE) NoPressRipple else LocalRippleConfiguration.current
    CompositionLocalProvider(
        LocalIndication provides indication,
        LocalRippleConfiguration provides configuration,
        content = content,
    )
}

/** Other colours for a part of the app. A plain MaterialTheme would bring back Material's own response to a press. */
@Composable
fun RecoloredTheme(
    colorScheme: ColorScheme,
    content: @Composable () -> Unit,
) {
    MaterialTheme(colorScheme = colorScheme, motionScheme = rememberAppMotionScheme()) { PressFeedbackProvider(content) }
}

/** Hovering and focus still show; only the wave of a press is gone. */
@OptIn(ExperimentalMaterial3Api::class)
private val NoPressRipple =
    RippleConfiguration(
        rippleAlpha =
            RippleAlpha(
                draggedAlpha = 0.16f,
                focusedAlpha = 0.1f,
                hoveredAlpha = 0.08f,
                pressedAlpha = 0f,
            ),
    )

/** Shrinks a control that draws its own press ripple. For anything clickable inside another clickable use the indication. */
@Composable
fun Modifier.pressEffect(enabled: Boolean = true): Modifier {
    val style = currentPressStyle()
    return if (style == null || !enabled) this else then(PressEffectElement(style))
}

/** Calls [control] with a modifier that shrinks it, and without its own wave when it shrinks. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PressedControl(
    modifier: Modifier,
    enabled: Boolean,
    control: @Composable (Modifier) -> Unit,
) {
    val style = currentPressStyle()
    if (style == null) {
        control(modifier)
    } else {
        CompositionLocalProvider(LocalRippleConfiguration provides NoPressRipple) {
            control(if (enabled) modifier.then(PressEffectElement(style)) else modifier)
        }
    }
}

/** The mini player answers with a slight shrink even when the rest of the app only ripples. */
@Composable
fun rememberMiniPlayerPressScale(): Float {
    val width = LocalWindowInfo.current.containerSize.width
    val widestShrink = with(LocalDensity.current) { WidestShrink.toPx() }
    val style = currentPressStyle()
    return when {
        style != null -> style.scale(1f, width.toFloat(), widestShrink)
        Settings.shared.pressEffect == PressEffect.NONE || isMotionReduced() -> 1f
        else -> 0.98f
    }
}

private class PressAnimation {
    val pressed = Animatable(0f)
    private var job: Job? = null

    fun press(scope: CoroutineScope) {
        job?.cancel()
        job = scope.launch { pressed.animateTo(1f, tween(PRESS_MS)) }
    }

    /** Waits for the press to get to the bottom: a quick tap would otherwise show nothing. */
    fun release(
        scope: CoroutineScope,
        style: PressStyle,
        onEnd: () -> Unit = {},
    ) {
        val press = job
        job =
            scope.launch {
                press?.join()
                pressed.animateTo(0f, if (style.bounces) spring(0.38f, 550f, 0.002f) else spring(1f, 900f, 0.002f))
                onEnd()
            }
    }
}

private data class PressIndication(
    private val style: PressStyle,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressIndicationNode(interactionSource, style)
}

private class PressIndicationNode(
    private val interactions: InteractionSource,
    private val style: PressStyle,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private val animation = PressAnimation()
    private var hovered by mutableIntStateOf(0)
    private var focused by mutableIntStateOf(0)

    override fun onAttach() {
        coroutineScope.launch {
            interactions.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> animation.press(coroutineScope)
                    is PressInteraction.Release, is PressInteraction.Cancel -> animation.release(coroutineScope, style)
                    is HoverInteraction.Enter -> hovered++
                    is HoverInteraction.Exit -> hovered--
                    is FocusInteraction.Focus -> focused++
                    is FocusInteraction.Unfocus -> focused--
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val pressed = animation.pressed.value
        if (pressed == 0f) {
            drawContent()
        } else {
            scale(style.scale(pressed, size.width, WidestShrink.toPx())) { this@draw.drawContent() }
        }
        val overlay =
            when {
                focused > 0 -> 0.1f
                hovered > 0 -> 0.08f
                else -> 0f
            }
        if (overlay > 0f) drawRect(currentValueOf(LocalContentColor), alpha = overlay)
    }
}

private data class PressEffectElement(
    private val style: PressStyle,
) : ModifierNodeElement<PressEffectNode>() {
    override fun create() = PressEffectNode(style)

    override fun update(node: PressEffectNode) {
        node.style = style
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "pressEffect"
    }
}

private class PressEffectNode(
    var style: PressStyle,
) : DelegatingNode(),
    LayoutModifierNode {
    private val animation = PressAnimation()
    private var moving by mutableStateOf(false)

    init {
        delegate(
            SuspendingPointerInputModifierNode {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val quick = withTimeoutOrNull(PRESS_DELAY_MS) { awaitPressEnd() }
                    if (quick == false) return@awaitEachGesture
                    moving = true
                    animation.press(coroutineScope)
                    if (quick == null) awaitPressEnd()
                    animation.release(coroutineScope, style) { moving = false }
                }
            },
        )
    }

    /** False when the finger scrolls or leaves the control. */
    private suspend fun AwaitPointerEventScope.awaitPressEnd(): Boolean {
        val bounds = Rect(Offset.Zero, size.toSize()).inflate(extendedTouchPadding.width)
        while (true) {
            val changes = awaitPointerEvent(PointerEventPass.Final).changes
            if (changes.all { !it.pressed }) return true
            if (changes.any { (it.isConsumed && it.positionChangedIgnoreConsumed()) || !bounds.contains(it.position) }) return false
        }
    }

    // A node that is reused for another item must not carry the press along.
    override fun onReset() {
        moving = false
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints,
    ): MeasureResult {
        val child = measurable.measure(constraints)
        val density: Density = this
        return layout(child.width, child.height) {
            if (moving) {
                child.placeWithLayer(0, 0) {
                    val scale = style.scale(animation.pressed.value, size.width, with(density) { WidestShrink.toPx() })
                    scaleX = scale
                    scaleY = scale
                }
            } else {
                child.place(0, 0)
            }
        }
    }
}
