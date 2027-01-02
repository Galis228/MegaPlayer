package com.megaplayer.shared.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.gestures_preview
import com.megaplayer.shared.generated.resources.gestures_reselect_off
import com.megaplayer.shared.generated.resources.gestures_reselect_on
import com.megaplayer.shared.generated.resources.gestures_seconds
import com.megaplayer.shared.generated.resources.gestures_section_music
import com.megaplayer.shared.generated.resources.gestures_tab_library
import com.megaplayer.shared.generated.resources.gestures_tab_you
import com.megaplayer.shared.generated.resources.gestures_zone_brightness
import com.megaplayer.shared.generated.resources.gestures_zone_dismiss
import com.megaplayer.shared.generated.resources.gestures_zone_fullscreen
import com.megaplayer.shared.generated.resources.gestures_zone_hold
import com.megaplayer.shared.generated.resources.gestures_zone_hold_short
import com.megaplayer.shared.generated.resources.gestures_zone_minimize
import com.megaplayer.shared.generated.resources.gestures_zone_open
import com.megaplayer.shared.generated.resources.gestures_zone_other_song
import com.megaplayer.shared.generated.resources.gestures_zone_pause
import com.megaplayer.shared.generated.resources.gestures_zone_pinch
import com.megaplayer.shared.generated.resources.gestures_zone_tap
import com.megaplayer.shared.generated.resources.gestures_zone_taps_seek
import com.megaplayer.shared.generated.resources.gestures_zone_two_taps
import com.megaplayer.shared.generated.resources.gestures_zone_up_to
import com.megaplayer.shared.generated.resources.gestures_zone_volume
import com.megaplayer.shared.generated.resources.home
import com.megaplayer.shared.generated.resources.percent_symbol
import com.megaplayer.shared.settings.SHORTS_SEEK_SECONDS
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.inVideoLevelZone
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.icons.materialSymbol
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

private val PreviewHeight = 212.dp

/** A small model of the app: the enabled gestures are marked on it, and it answers to the real ones. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun GesturePreview(
    tabs: SettingsPageTabs,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val description = stringResource(Res.string.gestures_preview)
    // The model keeps its size, so its texts cannot follow the largest fonts.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1f))) {
        Crossfade(
            targetState = tabs.selected,
            animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(PreviewHeight)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clearAndSetSemantics { contentDescription = description },
            label = "gesturePreview",
        ) { tab ->
            when (tab) {
                PLAYER_GESTURES -> {
                    PlayerGesturePreview()
                }

                LIST_GESTURES -> {
                    SongSwipePreview()
                }

                TAB_GESTURES -> {
                    TabGesturePreview()
                }

                SHORTS_GESTURES -> {
                    ShortsGesturePreview()
                }

                // Left and right on a picture do not depend on the direction of writing.
                else -> {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { VideoGesturePreview() }
                }
            }
        }
    }
}

private enum class AnswerKind { SEEK, PAUSE, SPEED, BRIGHTNESS, VOLUME }

private class Answer(
    val kind: AnswerKind,
    val value: Float = 0f,
)

/** What the picture says to a gesture. A held one stays until the finger is gone. */
@Stable
private class AnswerBubble {
    var answer by mutableStateOf<Answer?>(null)
    var visible by mutableStateOf(false)
    var held by mutableStateOf(false)
    var turn by mutableIntStateOf(0)

    fun say(
        answer: Answer,
        hold: Boolean = false,
    ) {
        this.answer = answer
        visible = true
        held = hold
        turn++
    }

    fun release() {
        if (held) visible = false
        held = false
    }
}

@Composable
private fun VideoGesturePreview() {
    val settings = Settings.shared
    val bubble = remember { AnswerBubble() }
    LaunchedEffect(bubble.turn, bubble.held) {
        if (!bubble.held) {
            delay(900)
            bubble.visible = false
        }
    }
    val step = stringResource(Res.string.gestures_seconds, settings.videoSeekStepSeconds)
    val twoTaps = stringResource(Res.string.gestures_zone_two_taps)
    BoxWithConstraints(
        Modifier.fillMaxSize().nightScene(shade = 0.4f).pointerInput(Unit) { answerVideoGestures(settings, bubble) },
    ) {
        val width = maxWidth

        @Composable
        fun Level(
            brightness: Boolean,
            alignment: Alignment,
        ) = Zone(
            if (brightness) settings.videoGestureBrightness else settings.videoGestureVolume,
            Modifier.align(alignment).width(width * 0.2f),
        ) {
            ZoneIcon(if (brightness) GestureIcons.Sun else MegaPlayerIcons.AutoMirrored.Filled.VolumeUp)
            ZoneText(stringResource(if (brightness) Res.string.gestures_zone_brightness else Res.string.gestures_zone_volume))
            ZoneIcon(GestureIcons.Sideways, Modifier.rotate(90f))
        }

        @Composable
        fun Seek(
            sign: String,
            offset: Dp,
        ) = Zone(
            settings.videoGestureDoubleTapSeek,
            Modifier
                .align(Alignment.Center)
                .offset(x = offset, y = (-6).dp)
                .size(width * 0.18f, 80.dp)
                .dashedOval(),
        ) {
            ZoneText(twoTaps)
            ZoneText(sign + step, bold = true)
        }
        Level(brightness = !settings.videoGestureSwapSides, Alignment.CenterStart)
        Level(brightness = settings.videoGestureSwapSides, Alignment.CenterEnd)
        Seek("−", -width * 0.2f)
        Seek("+", width * 0.2f)
        Zone(settings.videoGestureDoubleTapPause, Modifier.align(Alignment.Center).offset(y = (-6).dp).width(width * 0.2f)) {
            ZoneIcon(MegaPlayerIcons.Filled.Pause)
            ZoneText(twoTaps)
        }
        Zone(settings.videoGestureSwipeSeek, Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ZoneIcon(GestureIcons.Sideways)
                val span = stringResource(Res.string.gestures_seconds, settings.videoSwipeSeekSpanSeconds)
                ZoneText(stringResource(Res.string.gestures_zone_up_to, span))
            }
        }
        // One after another, so that long words cannot cover each other.
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Zone(settings.videoGestureSwipeDownMinimize) { Pill(stringResource(Res.string.gestures_zone_minimize)) }
            Zone(settings.videoGestureSwipeUpFullscreen) { Pill(stringResource(Res.string.gestures_zone_fullscreen)) }
            Zone(settings.videoGestureLongPressSpeed) {
                Pill(stringResource(Res.string.gestures_zone_hold, holdSpeedLabel(settings.videoLongPressSpeed)))
            }
        }
        Zone(settings.videoGesturePinchZoom, Modifier.align(Alignment.BottomEnd).padding(10.dp)) {
            ZoneIcon(GestureIcons.Sideways, Modifier.rotate(-45f))
            ZoneText(stringResource(Res.string.gestures_zone_pinch))
        }
        val shown = animateFloatAsState(if (bubble.visible) 1f else 0f, label = "gestureAnswer")
        bubble.answer?.let { answer ->
            Text(
                answer.text(),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                modifier =
                    Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            alpha = shown.value
                            scaleX = 0.7f + 0.3f * shown.value
                            scaleY = scaleX
                        }.background(Color.Black.copy(alpha = 0.75f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun Answer.text(): String {
    val percent = "${(value * 100).roundToInt()}${stringResource(Res.string.percent_symbol)}"
    return when (kind) {
        AnswerKind.SEEK -> {
            (if (value < 0f) "−" else "+") + stringResource(Res.string.gestures_seconds, abs(value.roundToInt()))
        }

        AnswerKind.PAUSE -> {
            stringResource(Res.string.gestures_zone_pause)
        }

        AnswerKind.SPEED -> {
            holdSpeedLabel(value)
        }

        AnswerKind.BRIGHTNESS -> {
            "${stringResource(Res.string.gestures_zone_brightness)} $percent"
        }

        AnswerKind.VOLUME -> {
            "${stringResource(Res.string.gestures_zone_volume)} $percent"
        }
    }
}

private suspend fun PointerInputScope.answerVideoGestures(
    settings: Settings,
    bubble: AnswerBubble,
) {
    var lastTapAt = 0L
    var lastTapX = 0f
    var lastSeekAt = 0L
    var sum = 0
    awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        val holdAt = down.uptimeMillis + viewConfiguration.longPressTimeoutMillis
        var now = down.uptimeMillis
        var sideways: Boolean? = null
        var held = false
        var tapped = false
        try {
            while (true) {
                val event =
                    if (sideways == null && !held) {
                        withTimeoutOrNull((holdAt - now).coerceAtLeast(1L)) { awaitPointerEvent() }
                    } else {
                        awaitPointerEvent()
                    }
                if (event == null) {
                    held = true
                    if (settings.videoGestureLongPressSpeed) bubble.say(Answer(AnswerKind.SPEED, settings.videoLongPressSpeed), hold = true)
                    continue
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                now = change.uptimeMillis
                val moved = change.position - down.position
                if (!change.pressed) {
                    tapped = sideways == null && !held && !change.isConsumed
                    break
                }
                change.consume()
                if (held) continue
                if (sideways == null) {
                    if (moved.getDistance() < viewConfiguration.touchSlop) continue
                    sideways = abs(moved.x) > abs(moved.y)
                }
                if (sideways) {
                    if (settings.videoGestureSwipeSeek) {
                        bubble.say(Answer(AnswerKind.SEEK, moved.x / size.width * settings.videoSwipeSeekSpanSeconds), hold = true)
                    }
                } else {
                    val brightness = (down.position.x < size.width / 2f) != settings.videoGestureSwapSides
                    val inZone =
                        inVideoLevelZone(
                            down.position.x,
                            down.position.y,
                            size.width.toFloat(),
                            size.height.toFloat(),
                            settings.videoLevelZoneWidthPercent,
                            settings.videoLevelZoneHeightPercent,
                        )
                    if (inZone && if (brightness) settings.videoGestureBrightness else settings.videoGestureVolume) {
                        val level = 0.5f - moved.y / (size.height * 0.8f) * settings.videoGestureVerticalSensitivity / 100f
                        val kind = if (brightness) AnswerKind.BRIGHTNESS else AnswerKind.VOLUME
                        bubble.say(Answer(kind, level.coerceIn(0f, 1f)), hold = true)
                    }
                }
            }
        } finally {
            bubble.release()
        }
        if (!tapped) return@awaitEachGesture
        val x = down.position.x / size.width
        if (now - lastTapAt > 350 || abs(x - lastTapX) > 0.2f) {
            lastTapAt = now
            lastTapX = x
            return@awaitEachGesture
        }
        lastTapAt = 0L
        if (x > 1 / 3f && x < 2 / 3f) {
            if (settings.videoGestureDoubleTapPause) bubble.say(Answer(AnswerKind.PAUSE))
        } else if (settings.videoGestureDoubleTapSeek) {
            val step = if (x < 0.5f) -settings.videoSeekStepSeconds else settings.videoSeekStepSeconds
            val follows = settings.videoSeekAccumulate && now - lastSeekAt < 1_300 && (sum < 0) == (step < 0)
            sum = if (follows) sum + step else step
            lastSeekAt = now
            bubble.say(Answer(AnswerKind.SEEK, sum.toFloat()))
        }
    }
}

@Composable
private fun ShortsGesturePreview() {
    val settings = Settings.shared
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .fillMaxHeight()
                .aspectRatio(9 / 16f)
                .nightScene(shade = 0.35f)
                .padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Zone(settings.shortsTapPause) {
                ZoneIcon(MegaPlayerIcons.Filled.Pause)
                ZoneText(stringResource(Res.string.gestures_zone_tap))
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                val step = stringResource(Res.string.gestures_seconds, SHORTS_SEEK_SECONDS)
                Zone(settings.shortsDoubleTapSeek) { ZoneText("−$step", bold = true) }
                Zone(settings.shortsDoubleTapLike) { ZoneIcon(MegaPlayerIcons.Filled.Favorite) }
                Zone(settings.shortsDoubleTapSeek) { ZoneText("+$step", bold = true) }
            }
            Zone(settings.shortsDoubleTapSeek || settings.shortsDoubleTapLike) {
                ZoneText(stringResource(Res.string.gestures_zone_two_taps))
            }
            Zone(settings.shortsLongPressSpeed) {
                ZoneIcon(MegaPlayerIcons.Outlined.FastForward)
                ZoneText(stringResource(Res.string.gestures_zone_hold_short, holdSpeedLabel(settings.videoLongPressSpeed)))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PlayerGesturePreview() {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(colors.surfaceContainerHighest)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
                contentAlignment = Alignment.Center,
            ) {
                if (settings.swipeThumbnail) {
                    Icon(GestureIcons.Sideways, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(34.dp))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(stringResource(Res.string.gestures_zone_other_song), settings.swipeThumbnail)
                val step = stringResource(Res.string.gestures_seconds, settings.seekDurationSeconds)
                Tag(stringResource(Res.string.gestures_zone_taps_seek, step), settings.playerGestureDoubleTapSeek)
                Tag(stringResource(Res.string.gestures_zone_minimize), settings.playerGestureSwipeDownCollapse)
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(CircleShape)
                .background(colors.primaryContainer)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(colors.primary))
            Tag("← →", settings.miniPlayerSwipeTracks)
            Tag(stringResource(Res.string.gestures_zone_open), settings.miniPlayerSwipeExpand)
            Tag(stringResource(Res.string.gestures_zone_dismiss), settings.miniPlayerSwipeDismiss)
        }
    }
}

@Composable
private fun Tag(
    text: String,
    on: Boolean,
) {
    val alpha by animateFloatAsState(if (on) 1f else 0.35f, label = "gestureTag")
    Text(
        text,
        maxLines = 1,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
        style = MaterialTheme.typography.labelLarge,
        textDecoration = if (on) null else TextDecoration.LineThrough,
        modifier =
            Modifier
                .graphicsLayer { this.alpha = alpha }
                .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun TabGesturePreview() {
    val settings = Settings.shared
    Column(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        Segments(listOf(stringResource(Res.string.gestures_section_music), "YouTube", "Shorts"), settings.swipeBetweenSections)
        val home = stringResource(Res.string.home)
        val library = stringResource(Res.string.gestures_tab_library)
        Segments(listOf(home, library, stringResource(Res.string.gestures_tab_you)), settings.swipeBetweenTabs)
        Text(
            stringResource(if (settings.tabReselectScrollTop) Res.string.gestures_reselect_on else Res.string.gestures_reselect_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Segments(
    names: List<String>,
    swipes: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            names.forEachIndexed { index, name ->
                Text(
                    name,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (index == 0) colors.onPrimary else colors.onSurface,
                    modifier =
                        Modifier
                            .weight(1f)
                            .background(
                                if (index == 0) colors.primary else colors.surfaceContainerHighest,
                                RoundedCornerShape(if (index == 0) 20.dp else 12.dp),
                            ).padding(horizontal = 4.dp, vertical = 10.dp),
                )
            }
        }
        Icon(
            if (swipes) GestureIcons.Sideways else MegaPlayerIcons.Outlined.Close,
            contentDescription = null,
            tint = if (swipes) colors.primary else colors.outline,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** A part of the picture that answers to a gesture; it fades when the gesture is off. */
@Composable
private fun Zone(
    on: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val alpha = animateFloatAsState(if (on) 1f else 0.15f, label = "gestureZone")
    Column(
        Modifier.graphicsLayer { this.alpha = alpha.value }.then(modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        content = content,
    )
}

@Composable
private fun ZoneIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) = Icon(icon, contentDescription = null, tint = Color.White, modifier = modifier.size(22.dp))

@Composable
private fun ZoneText(
    text: String,
    bold: Boolean = false,
) = Text(
    text,
    color = Color.White,
    fontSize = if (bold) 15.sp else 12.sp,
    lineHeight = 18.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
    maxLines = 1,
    softWrap = false,
    overflow = TextOverflow.Visible,
)

@Composable
private fun Pill(text: String) =
    Text(
        text,
        color = Color.White,
        fontSize = 12.sp,
        maxLines = 1,
        modifier = Modifier.background(Color.Black.copy(alpha = 0.7f), CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
    )

private fun Modifier.dashedOval(): Modifier =
    drawBehind {
        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
        drawOval(Color.White.copy(alpha = 0.6f), style = Stroke(2.dp.toPx(), pathEffect = dash))
    }

/** Mountains at dusk: a picture of its own, so that the preview needs no video. */
private fun Modifier.nightScene(shade: Float): Modifier =
    drawWithCache {
        val sky = Brush.verticalGradient(listOf(Color(0xFF16273F), Color(0xFF4A5D7C), Color(0xFFC08A5E), Color(0xFF8A5E48)))

        fun ridge(vararg heights: Float) =
            Path().apply {
                moveTo(0f, size.height)
                heights.forEachIndexed { index, part -> lineTo(size.width * index / (heights.size - 1), size.height * part) }
                lineTo(size.width, size.height)
                close()
            }
        val far = ridge(0.78f, 0.70f, 0.82f, 0.64f, 0.80f, 0.68f, 0.76f)
        val near = ridge(0.92f, 0.86f, 0.90f, 0.95f, 0.88f, 0.92f, 0.85f)
        onDrawBehind {
            drawRect(sky)
            drawCircle(Color(0xFFFFD68A), radius = size.minDimension * 0.13f, center = Offset(size.width * 0.7f, size.height * 0.6f))
            drawPath(far, Color(0xFF2B3A52))
            drawPath(near, Color(0xFF141C2B))
            drawRect(Color.Black.copy(alpha = shade))
        }
    }

internal object GestureIcons {
    val Sideways: ImageVector by lazy {
        materialSymbol(
            name = "Gestures.Sideways",
            pathData =
                "M40-480l180-180 56 57-83 83h574l-83-83 56-57 180 180-180 180-56-57 83-83H193l83 83-56 57L40-480Z",
        )
    }

    val Sun: ImageVector by lazy {
        materialSymbol(
            name = "Gestures.Sun",
            pathData =
                "M480-360q50 0 85-35t35-85q0-50-35-85t-85-35q-50 0-85 35t-35 85q0 50 35 85t85 35Zm0 80q-83 0-141.5-58.5T280-480" +
                    "q0-83 58.5-141.5T480-680q83 0 141.5 58.5T680-480q0 83-58.5 141.5T480-280ZM200-440H40v-80h160v80Z" +
                    "M920-440H760v-80h160v80ZM440-760v-160h80v160h-80ZM440-40v-160h80v160h-80ZM256-650l-101-97 57-59 96 100-52 56Z" +
                    "M748-154l-97-101 53-55 101 97-57 59ZM650-704l97-101 59 57-100 96-56-52ZM154-212l101-97 55 53-97 101-59-57Z",
        )
    }

    /** A fingertip and the waves around it. */
    val Hand: ImageVector by lazy {
        materialSymbol(
            name = "Gestures.Touch",
            pathData =
                "M480-360q-50 0-85-35t-35-85q0-50 35-85t85-35q50 0 85 35t35 85q0 50-35 85t-85 35Z" +
                    "M480-200q-117 0-198.5-81.5T200-480q0-117 81.5-198.5T480-760q117 0 198.5 81.5T760-480q0 117-81.5 198.5T480-200Z" +
                    "M480-280q83 0 141.5-58.5T680-480q0-83-58.5-141.5T480-680q-83 0-141.5 58.5T280-480q0 83 58.5 141.5T480-280Z",
        )
    }
}
