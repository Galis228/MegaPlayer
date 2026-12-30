@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.add_to_queue
import com.megaplayer.shared.generated.resources.appearance_player
import com.megaplayer.shared.generated.resources.motion_sample_album
import com.megaplayer.shared.generated.resources.motion_sample_art
import com.megaplayer.shared.generated.resources.motion_sample_artist
import com.megaplayer.shared.generated.resources.motion_sample_list
import com.megaplayer.shared.generated.resources.motion_sample_long_title
import com.megaplayer.shared.generated.resources.motion_sample_music
import com.megaplayer.shared.generated.resources.motion_sample_page
import com.megaplayer.shared.generated.resources.motion_sample_popup
import com.megaplayer.shared.generated.resources.motion_sample_press
import com.megaplayer.shared.generated.resources.motion_sample_press_me
import com.megaplayer.shared.generated.resources.motion_sample_show
import com.megaplayer.shared.generated.resources.motion_sample_subscribe
import com.megaplayer.shared.generated.resources.motion_sample_tabs
import com.megaplayer.shared.generated.resources.play_next
import com.megaplayer.shared.generated.resources.subscribe
import com.megaplayer.shared.generated.resources.subscribed
import com.megaplayer.shared.generated.resources.video
import com.megaplayer.shared.settings.PlayerExpandAnimation
import com.megaplayer.shared.settings.PopupAnimation
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SwitchTransition
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.ExpressiveFilterChip
import com.megaplayer.shared.ui.components.ListAppearanceState
import com.megaplayer.shared.ui.components.LocalListAppearance
import com.megaplayer.shared.ui.components.SubscribeConfetti
import com.megaplayer.shared.ui.components.listAppearance
import com.megaplayer.shared.ui.components.playbackMarquee
import com.megaplayer.shared.ui.components.popupHiddenScale
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.NavigationPattern
import com.megaplayer.shared.ui.navigation.rememberNavigationMotion
import com.megaplayer.shared.ui.theme.isMotionReduced
import com.megaplayer.shared.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val StageHeight = 214.dp

private enum class MotionSample(
    val title: StringResource,
    /** The settings this sample shows. A change of one of them plays it. */
    val settings: Settings.() -> List<Any>,
) {
    PAGE(Res.string.motion_sample_page, { listOf(pageTransition, pageOpenFromCard, predictiveBackAnimation) }),
    TABS(Res.string.motion_sample_tabs, { listOf(tabTransition, sectionTransition) }),
    PRESS(Res.string.motion_sample_press, { listOf(pressEffect, pressScalePercent, playerButtonMorph) }),
    LIST(Res.string.motion_sample_list, { listOf(listAppearance, listStaggerMs) }),
    PLAYER(Res.string.appearance_player, { listOf(playerExpandAnimation) }),
    POPUP(Res.string.motion_sample_popup, { listOf(popupAnimation) }),
    ART(Res.string.motion_sample_art, { listOf(artworkTransition, colorTransition, titleMarquee, expressiveMiniPlayerShapeMotion) }),
    VIDEO(Res.string.video, { listOf(videoFullscreenDurationMs) }),
    SUBSCRIBE(Res.string.motion_sample_subscribe, { listOf(subscribeConfetti) }),
}

/** Small scenes that move the way the settings below say. They use the same springs and transitions as the app itself. */
@Composable
internal fun AnimationsPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    var sample by remember { mutableStateOf(MotionSample.PAGE) }
    var run by remember { mutableIntStateOf(0) }
    val general = listOf(settings.animationStrength, settings.animationSpeed, settings.reduceMotionMode)
    val current = MotionSample.entries.map { it.settings(settings) }
    val shown = remember { arrayOf(general, current) }
    LaunchedEffect(general, current) {
        if (shown[0] == general && shown[1] == current) return@LaunchedEffect
        val changed = MotionSample.entries.filter { shown[1][it.ordinal] != current[it.ordinal] }
        shown[0] = general
        shown[1] = current
        // A ready-made set changes many things at once, so whatever is open plays again.
        changed.singleOrNull()?.let { sample = it }
        run++
    }
    Column(modifier.fillMaxWidth()) {
        Surface(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .height(StageHeight)
                    .clearAndSetSemantics {},
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            key(sample, run) {
                Box(Modifier.fillMaxSize()) {
                    when (sample) {
                        MotionSample.PAGE -> PageSample()
                        MotionSample.TABS -> TabsSample()
                        MotionSample.PRESS -> PressSample()
                        MotionSample.LIST -> ListSample()
                        MotionSample.PLAYER -> PlayerSample()
                        MotionSample.POPUP -> PopupSample()
                        MotionSample.ART -> ArtSample()
                        MotionSample.VIDEO -> VideoSample()
                        MotionSample.SUBSCRIBE -> SubscribeSample()
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MotionSample.entries.forEach { entry ->
                val title = stringResource(entry.title)
                val show = stringResource(Res.string.motion_sample_show, title)
                ExpressiveFilterChip(
                    selected = entry == sample,
                    onClick = {
                        sample = entry
                        run++
                    },
                    label = { Text(title) },
                    modifier = Modifier.semantics { contentDescription = show },
                )
            }
        }
    }
}

/** A pause between the moves of a scene, shorter when the animations are faster or gone. */
private suspend fun pause(millis: Int) {
    delay(if (isMotionReduced()) minOf(millis, 250).toLong() else (millis / Settings.shared.animationSpeed).toLong())
}

@Composable
private fun artBrush(turned: Boolean = false): Brush =
    with(MaterialTheme.colorScheme) {
        Brush.linearGradient(if (turned) listOf(onTertiaryContainer, tertiary, primaryContainer) else listOf(tertiaryContainer, primary))
    }

@Composable
private fun SampleRow(
    index: Int,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.onSurface
    Row(
        modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(36.dp).background(artBrush(), RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth(0.7f - index * 0.09f).height(9.dp).background(color.copy(alpha = 0.8f), CircleShape))
            Box(Modifier.fillMaxWidth(0.44f - index * 0.05f).height(7.dp).background(color.copy(alpha = 0.45f), CircleShape))
        }
    }
}

@Composable
private fun SampleRows(
    count: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { repeat(count) { SampleRow(it) } }
}

@Composable
private fun PageSample() {
    val motion = rememberNavigationMotion()
    var opened by remember { mutableStateOf(false) }
    val back = remember { Animatable(0f) }
    val card = remember { MutableInteractionSource() }
    LaunchedEffect(Unit) {
        pause(500)
        val press = PressInteraction.Press(Offset.Zero)
        card.emit(press)
        pause(120)
        card.emit(PressInteraction.Release(press))
        opened = true
        pause(1500)
        if (motion.followsBack) back.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        opened = false
    }
    AnimatedContent(
        targetState = opened,
        transitionSpec = {
            motion.transition(NavigationPattern.Expressive, isPop = !targetState, origin = TransformOrigin(0.5f, 0.7f)) using null
        },
        label = "samplePage",
    ) { page ->
        if (page) {
            Row(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val scale = 1f - 0.14f * back.value
                        scaleX = scale
                        scaleY = scale
                        translationX = 26.dp.toPx() * back.value
                        clip = back.value > 0f
                        shape = RoundedCornerShape(28.dp * back.value)
                    }.background(MaterialTheme.colorScheme.surface)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(92.dp).background(artBrush(), RoundedCornerShape(20.dp)))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.motion_sample_album), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(Res.string.motion_sample_artist),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    repeat(2) { SampleRow(it) }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        repeat(3) { column ->
                            val chosen = row == 1 && column == 1
                            val shape = RoundedCornerShape(16.dp)
                            val fill = if (chosen) artBrush() else SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(shape)
                                    .then(if (chosen) Modifier.clickable(interactionSource = card) {} else Modifier)
                                    .background(fill, shape),
                            )
                        }
                    }
                }
            }
        }
    }
}

private class SampleStep(
    val content: Int,
    val tab: Int,
    val section: Int,
    val direction: Int,
    val style: () -> SwitchTransition,
)

private val sampleSteps =
    listOf(
        SampleStep(0, tab = 0, section = 0, direction = 0) { SwitchTransition.NONE },
        SampleStep(1, tab = 1, section = 0, direction = 1) { Settings.shared.tabTransition },
        SampleStep(0, tab = 0, section = 0, direction = -1) { Settings.shared.tabTransition },
        SampleStep(2, tab = 0, section = 1, direction = 1) { Settings.shared.sectionTransition },
    )

@Composable
private fun TabsSample() {
    val motion = rememberNavigationMotion()
    val colors = MaterialTheme.colorScheme
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        pause(500)
        step = 1
        pause(900)
        step = 2
        pause(900)
        step = 3
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(stringResource(Res.string.motion_sample_music), "YouTube", "Shorts").forEachIndexed { index, name ->
                val chosen = index == sampleSteps[step].section
                Box(
                    Modifier
                        .weight(1f)
                        .height(34.dp)
                        .background(
                            if (chosen) colors.primary else colors.surfaceContainerHighest,
                            RoundedCornerShape(if (chosen) 17.dp else 10.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        name,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (chosen) colors.onPrimary else colors.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val next = sampleSteps[targetState]
                motion.switchTransition(next.style(), next.direction) using null
            },
            modifier = Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(0.dp)),
            label = "sampleTabs",
        ) { shown ->
            when (sampleSteps[shown].content) {
                0 -> {
                    SampleRows(2)
                }

                1 -> {
                    Row(Modifier.fillMaxSize().padding(16.dp, 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(3) {
                            Box(Modifier.weight(1f).fillMaxHeight().background(colors.tertiaryContainer, RoundedCornerShape(14.dp)))
                        }
                    }
                }

                else -> {
                    Box(
                        Modifier.fillMaxSize().padding(16.dp, 10.dp).background(colors.primaryContainer, RoundedCornerShape(18.dp)),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().height(46.dp).background(colors.surfaceContainer),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(
                MegaPlayerIcons.Outlined.Home,
                MegaPlayerIcons.Outlined.LibraryMusic,
                MegaPlayerIcons.Outlined.AccountCircle,
            ).forEachIndexed { index, icon ->
                val chosen = index == sampleSteps[step].tab
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (chosen) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    modifier =
                        Modifier
                            .then(if (chosen) Modifier.background(colors.secondaryContainer, CircleShape) else Modifier)
                            .padding(horizontal = 18.dp, vertical = 5.dp)
                            .size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun PressSample() {
    val sources = remember { List(3) { MutableInteractionSource() } }
    val chip = remember { MutableInteractionSource() }
    val haptics = rememberMegaPlayerHaptics()
    LaunchedEffect(Unit) {
        suspend fun tap(source: MutableInteractionSource) {
            val press = PressInteraction.Press(Offset.Zero)
            source.emit(press)
            pause(160)
            source.emit(PressInteraction.Release(press))
            pause(490)
        }
        pause(350)
        tap(sources[1])
        tap(sources[2])
        tap(chip)
    }
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.width(270.dp).height(64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(MegaPlayerIcons.Rounded.SkipPrevious, MegaPlayerIcons.Filled.PlayArrow, MegaPlayerIcons.Rounded.SkipNext)
                .forEachIndexed { index, icon ->
                    val main = index == 1
                    val pressed by sources[index].collectIsPressedAsState()
                    val morphs = pressed && Settings.shared.playerButtonMorph
                    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                    val rest = if (main) 1.9f else 0.8f
                    val weight by animateFloatAsState(if (morphs) rest * 1.35f else rest, spec, label = "sampleWeight")
                    val corner by animateFloatAsState(if (morphs) 14f else 32f, spec, label = "sampleCorner")
                    PressBox(
                        icon = icon,
                        source = sources[index],
                        shape = RoundedCornerShape(corner.coerceAtLeast(0f).dp),
                        main = main,
                        modifier = Modifier.weight(weight.coerceAtLeast(0.1f)).fillMaxHeight(),
                        onClick = { haptics.perform(HapticEvent.PRESS) },
                    )
                }
        }
        Box(
            Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable(interactionSource = chip) { haptics.perform(HapticEvent.PRESS) }
                .background(colors.surfaceContainerHighest, RoundedCornerShape(16.dp))
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center,
        ) { Text(stringResource(Res.string.motion_sample_press_me), style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun PressBox(
    icon: ImageVector,
    source: MutableInteractionSource,
    shape: Shape,
    main: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .clip(shape)
            .clickable(interactionSource = source, onClick = onClick)
            .background(if (main) colors.primary else colors.secondaryContainer, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = if (main) colors.onPrimary else colors.onSecondaryContainer, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun ListSample() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        pause(250)
        shown = true
    }
    if (!shown) return
    CompositionLocalProvider(LocalListAppearance provides remember { ListAppearanceState() }) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) { repeat(4) { SampleRow(it, Modifier.listAppearance()) } }
    }
}

/** A rounded panel between the place of the mini player and the whole stage. */
private class ExpandingShape(
    private val from: Rect,
    private val progress: Float,
    private val corner: Dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val whole = Rect(0f, 0f, size.width, size.height)
        return Outline.Rounded(RoundRect(lerp(from, whole, progress), CornerRadius(with(density) { corner.toPx() } * (1f - progress))))
    }
}

@Composable
private fun PlayerSample() {
    val colors = MaterialTheme.colorScheme
    val style = Settings.shared.playerExpandAnimation
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val progress = remember { Animatable(0f).apply { updateBounds(0f, 1f) } }
    LaunchedEffect(Unit) {
        pause(500)
        progress.animateTo(1f, spec)
        pause(1000)
        progress.animateTo(0f, spec)
    }
    SampleRows(3, Modifier.graphicsLayer { alpha = 0.5f })
    Box(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp)
                .fillMaxWidth()
                .height(48.dp)
                .background(colors.primaryContainer, RoundedCornerShape(22.dp))
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Box(Modifier.size(32.dp).background(artBrush(), RoundedCornerShape(8.dp))) }
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val shown = progress.value
                    clip = true
                    when (style) {
                        PlayerExpandAnimation.MORPH -> {
                            val inset = 10.dp.toPx()
                            val mini = Rect(inset, size.height - 58.dp.toPx(), size.width - inset, size.height - inset)
                            shape = ExpandingShape(mini, shown, 22.dp)
                        }

                        PlayerExpandAnimation.SLIDE -> {
                            translationY = (1f - shown) * size.height
                        }

                        PlayerExpandAnimation.FADE -> {
                            alpha = shown
                        }
                    }
                }.background(colors.primaryContainer)
                .padding(top = 18.dp, start = 24.dp, end = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(110.dp)
                    .graphicsLayer {
                        if (style == PlayerExpandAnimation.MORPH) {
                            val left = 1f - progress.value
                            val scale = 1f - 0.71f * left
                            scaleX = scale
                            scaleY = scale
                            // From the middle of the stage to the start of the bar at its bottom.
                            translationX = -left * 120.dp.toPx() * if (rtl) -1f else 1f
                            translationY = left * 107.dp.toPx()
                        }
                    }.background(artBrush(), RoundedCornerShape(24.dp)),
            )
            Spacer(Modifier.height(20.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).background(colors.primary, CircleShape))
            Spacer(Modifier.height(12.dp))
            Box(Modifier.size(60.dp, 34.dp).background(colors.primary, CircleShape))
        }
    }
}

@Composable
private fun BoxScope.PopupSample() {
    val settings = Settings.shared
    val scheme = MaterialTheme.motionScheme
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        pause(350)
        opened = true
        pause(1700)
        opened = false
    }
    val animated = settings.popupAnimation != PopupAnimation.NONE
    val hidden = popupHiddenScale(settings.popupAnimation, settings.animationStrength)
    SampleRows(4, Modifier.graphicsLayer { alpha = 0.5f })
    AnimatedVisibility(
        visible = opened,
        enter =
            fadeIn(if (animated) scheme.fastEffectsSpec() else snap()) +
                scaleIn(if (animated) scheme.fastSpatialSpec() else snap(), hidden, TransformOrigin(1f, 0f)),
        exit = fadeOut(if (animated) scheme.fastEffectsSpec() else snap()),
        modifier = Modifier.align(Alignment.TopEnd).padding(18.dp),
    ) {
        Column(
            Modifier
                .width(200.dp)
                .shadow(6.dp, RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(24.dp))
                .padding(8.dp),
        ) {
            listOf(Res.string.play_next, Res.string.add_to_queue).forEach {
                Text(
                    stringResource(it),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun ArtSample() {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    var second by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        pause(1000)
        second = true
    }
    val container by animateColorAsState(
        if (second) colors.tertiaryContainer else colors.primaryContainer,
        if (settings.colorTransition) tween(900) else snap(),
        label = "sampleColor",
    )
    val turn = remember { Animatable(0f) }
    val turns = settings.expressiveMiniPlayerShapeMotion && !rememberReducedMotion()
    LaunchedEffect(turns) { if (turns) turn.animateTo(360f, infiniteRepeatable(tween(9000, easing = LinearEasing))) }
    Row(
        Modifier.fillMaxSize().background(container).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Crossfade(second, animationSpec = if (settings.artworkTransition) tween(500) else snap(), label = "sampleArt") { turned ->
            Box(Modifier.size(128.dp).background(artBrush(turned), RoundedCornerShape(26.dp)))
        }
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(Res.string.motion_sample_long_title),
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.playbackMarquee(initialDelayMillis = 700),
            )
            Text(
                stringResource(Res.string.motion_sample_artist),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
            Box(
                Modifier
                    .padding(top = 14.dp)
                    .size(48.dp)
                    .graphicsLayer { rotationZ = turn.value }
                    .background(colors.primary, MaterialShapes.Cookie9Sided.toShape()),
            )
        }
    }
}

@Composable
private fun VideoSample() {
    var full by remember { mutableStateOf(false) }
    val duration = Settings.shared.videoFullscreenDurationMs
    LaunchedEffect(Unit) {
        pause(500)
        full = true
        pause(duration + 1100)
        full = false
    }
    val progress by animateFloatAsState(if (full) 1f else 0f, tween(duration, easing = FastOutSlowInEasing), label = "sampleVideo")
    SampleRows(2, Modifier.padding(top = 104.dp).graphicsLayer { alpha = 0.6f })
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val side = 16.dp.toPx()
                clip = true
                shape = ExpandingShape(Rect(side, 14.dp.toPx(), size.width - side, 102.dp.toPx()), progress, 16.dp)
            }.background(artBrush(turned = true)),
    )
}

@Composable
private fun BoxScope.SubscribeSample() {
    var subscribed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        pause(400)
        subscribed = 1
    }
    Button(onClick = { subscribed++ }, modifier = Modifier.align(Alignment.Center)) {
        Text(stringResource(if (subscribed > 0) Res.string.subscribed else Res.string.subscribe))
    }
    SubscribeConfetti(subscribed, Modifier.fillMaxSize())
}
