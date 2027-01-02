package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.video_button_visible
import com.megaplayer.shared.generated.resources.video_buttons_close_editor
import com.megaplayer.shared.generated.resources.video_buttons_down
import com.megaplayer.shared.generated.resources.video_buttons_left
import com.megaplayer.shared.generated.resources.video_buttons_right
import com.megaplayer.shared.generated.resources.video_buttons_sample_title
import com.megaplayer.shared.generated.resources.video_buttons_up
import com.megaplayer.shared.settings.COMPACT_SEEK_HEIGHT
import com.megaplayer.shared.settings.COMPACT_TIME_HEIGHT
import com.megaplayer.shared.settings.COMPACT_TIME_MARGIN
import com.megaplayer.shared.settings.CompactVideoButtons
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VIDEO_GRID_COLUMNS
import com.megaplayer.shared.settings.VIDEO_GRID_ROWS
import com.megaplayer.shared.settings.VideoButton
import com.megaplayer.shared.settings.VideoButtonLayout
import com.megaplayer.shared.settings.VideoButtonLook
import com.megaplayer.shared.settings.VideoButtonRow
import com.megaplayer.shared.settings.VideoButtonSpace
import com.megaplayer.shared.settings.arrange
import com.megaplayer.shared.settings.buttonAt
import com.megaplayer.shared.settings.nudgedPlace
import com.megaplayer.shared.settings.rowHeight
import com.megaplayer.shared.settings.seekBottom
import com.megaplayer.shared.settings.snappedPlace
import com.megaplayer.shared.settings.titleSpan
import com.megaplayer.shared.ui.components.Dialog
import com.megaplayer.shared.ui.components.ExpressiveSwitch
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.video.VideoControlButton
import com.megaplayer.shared.ui.video.label
import org.jetbrains.compose.resources.stringResource

/** A phone held sideways, in dp. The examples are drawn at this size and then made smaller as a whole. */
private const val SAMPLE_WIDTH = 640f
private const val SAMPLE_HEIGHT = 360f
private const val SAMPLE_SEEK = 52f
private val FullSpace = VideoButtonSpace(SAMPLE_WIDTH, SAMPLE_HEIGHT, seekHeight = SAMPLE_SEEK)

/** The player over the page of a video, on a phone held upright. */
private const val COMPACT_WIDTH = 400f
private val CompactSpace = VideoButtonSpace(COMPACT_WIDTH, COMPACT_WIDTH * 9 / 16, seekHeight = COMPACT_SEEK_HEIGHT, compact = true)
private val AllButtons = VideoButton.entries.toSet()

/** Which button is being changed, and the place of the one under a finger, which is saved when the finger is gone. */
@Stable
internal class VideoButtonEditor(
    private val isCompact: () -> Boolean = { false },
) {
    /** Whether the small player is being changed, which has buttons of its own. */
    val compact get() = isCompact()
    val space get() = if (compact) CompactSpace else FullSpace
    val buttons get() = if (compact) CompactVideoButtons else AllButtons

    private var chosen by mutableStateOf(VideoButton.PLAY)
    var selected
        get() = chosen.takeIf { it in buttons } ?: VideoButton.PLAY
        set(value) {
            chosen = value
        }
    var dragged by mutableStateOf<VideoButtonLook?>(null)
        private set

    private var stored
        get() = if (compact) Settings.shared.videoCompactButtons else Settings.shared.videoButtons
        set(value) {
            if (compact) Settings.shared.videoCompactButtons = value else Settings.shared.videoButtons = value
        }
    val isChanged get() = stored.isNotEmpty()

    private val saved get() = VideoButtonLayout.read(stored)
    val layout get() = dragged?.let { saved.with(selected, it) } ?: saved
    val look get() = layout[selected]
    val boxes get() = layout.arrange(buttons, space)

    fun change(look: VideoButtonLook) {
        stored = saved.with(selected, look).save()
    }

    fun resetAll() {
        stored = ""
    }

    /** Returns whether the button took another place. */
    fun drag(
        x: Float,
        y: Float,
    ): Boolean {
        val before = look
        val inRow = before.copy(place = null)
        val home = saved.with(selected, inRow).arrange(buttons, space)[selected]
        dragged = before.copy(place = snappedPlace(x, y, space, home))
        return dragged != before
    }

    fun drop() {
        dragged?.let(::change)
        dragged = null
    }

    fun nudge(
        columns: Int,
        rows: Int,
    ) {
        val box = boxes[selected] ?: return
        // The first places in this direction may be taken by the seek bar.
        for (step in 1..VIDEO_GRID_ROWS) {
            val next = look.copy(place = nudgedPlace(box, columns * step, rows * step, space))
            val there = saved.with(selected, next).arrange(buttons, space)[selected] ?: return
            val moved = (there.left - box.left) * columns + (there.top - box.top) * rows
            if (moved > 0.5f) return change(next)
        }
    }
}

/**
 * A picture of 16:9 whose contents are laid out as on a phone held sideways, or [width] dp wide, and drawn smaller.
 * [content] gets how much smaller.
 */
@Composable
internal fun SampleVideoScreen(
    modifier: Modifier = Modifier,
    shade: Float = 0f,
    width: Float = SAMPLE_WIDTH,
    content: @Composable BoxScope.(scale: Float) -> Unit,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.aspectRatio(16 / 9f).clip(RoundedCornerShape(16.dp)).background(Color.Black)) {
            Canvas(Modifier.matchParentSize()) {
                drawSampleScene()
                drawRect(Color.Black.copy(alpha = shade))
            }
            val scale = maxWidth.value / width
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, fontScale = 1f)) {
                Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) { content(scale) }
            }
        }
    }
}

/** The player with its real buttons: a tap chooses one, a finger moves it. */
@Composable
internal fun VideoButtonsScreen(
    editor: VideoButtonEditor,
    modifier: Modifier = Modifier,
) = SampleVideoScreen(modifier, shade = 0.35f, width = editor.space.width) { scale ->
    val haptics = rememberMegaPlayerHaptics()
    val currentScale by rememberUpdatedState(scale)
    val boxes = editor.boxes
    val layout = editor.layout
    val space = editor.space
    if (editor.compact) {
        CompactSampleTime(space, rowHeight = layout.rowHeight(VideoButtonRow.BOTTOM, editor.buttons, space))
    } else {
        SampleTitle(layout.titleSpan(AllButtons, boxes, space))
        SampleSeekBar(bottom = layout.seekBottom(AllButtons, space))
    }
    if (editor.dragged != null) EditorGrid()
    editor.buttons.forEach { button ->
        val box = boxes[button] ?: return@forEach
        val name = stringResource(button.label(editor.compact))
        val chosen = button == editor.selected
        Box(
            Modifier
                .absoluteOffset(box.left.dp, box.top.dp)
                .size(box.size.dp)
                .focusProperties { canFocus = false }
                .clearAndSetSemantics {
                    contentDescription = name
                    role = Role.Button
                    selected = chosen
                    onClick {
                        editor.selected = button
                        true
                    }
                },
        ) {
            VideoControlButton(button, layout[button], box.size.dp, description = null, compact = editor.compact) {}
            if (chosen) {
                Box(Modifier.matchParentSize().border((2 / scale).dp, MaterialTheme.colorScheme.tertiaryContainer, CircleShape))
            }
        }
    }
    // Above the buttons, which would answer to the finger themselves.
    Box(
        Modifier.matchParentSize().pointerInput(editor) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val shown = editor.boxes
                val reach = 20 / currentScale
                // Anywhere else the finger scrolls the page.
                val button =
                    shown.buttonAt(
                        down.position.x
                            .toDp()
                            .value,
                        down.position.y
                            .toDp()
                            .value,
                        reach,
                    ) ?: return@awaitEachGesture
                val from = shown.getValue(button)
                down.consume()
                var moves = false
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        val moved = change.position - down.position
                        change.consume()
                        if (!change.pressed) {
                            if (!moves) {
                                editor.selected = button
                                haptics.perform(HapticEvent.PRESS)
                            }
                            break
                        }
                        if (!moves && moved.getDistance() > viewConfiguration.touchSlop) {
                            moves = true
                            editor.selected = button
                            haptics.perform(HapticEvent.DRAG_START)
                        }
                        if (moves && editor.drag(from.centerX + moved.x.toDp().value, from.centerY + moved.y.toDp().value)) {
                            haptics.perform(HapticEvent.SEGMENT_TICK)
                        }
                    }
                } finally {
                    editor.drop()
                }
            }
        },
    )
}

@Composable
private fun SampleTitle(span: ClosedFloatingPointRange<Float>) {
    val width = span.endInclusive - span.start
    if (width < 24f) return
    Text(
        stringResource(Res.string.video_buttons_sample_title),
        color = Color.White,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.absoluteOffset(span.start.dp, 20.dp).width(width.dp).clearAndSetSemantics {},
    )
}

@Composable
private fun SampleSeekBar(bottom: Float) {
    Column(
        Modifier
            .absoluteOffset(0.dp, (bottom - SAMPLE_SEEK).dp)
            .fillMaxWidth()
            .height(SAMPLE_SEEK.dp)
            .padding(horizontal = 16.dp)
            .clearAndSetSemantics {},
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("1:24", color = Color.White, fontSize = 13.sp)
            Text("−3:10", color = Color.White, fontSize = 13.sp)
        }
        Canvas(Modifier.fillMaxWidth().weight(1f)) {
            val bar = 3.dp.toPx()
            val top = (size.height - bar) / 2
            drawRect(Color.White.copy(alpha = 0.3f), Offset(0f, top), Size(size.width, bar))
            drawRect(Color(0xFFFF0033), Offset(0f, top), Size(size.width * 0.3f, bar))
            drawCircle(Color(0xFFFF0033), 7.dp.toPx(), Offset(size.width * 0.3f, size.height / 2))
        }
    }
}

/** The time in the lower row and the thin bar at the edge, as the small player has them. */
@Composable
private fun CompactSampleTime(
    space: VideoButtonSpace,
    rowHeight: Float,
) {
    val row = rowHeight.coerceAtLeast(COMPACT_TIME_HEIGHT)
    Box(
        Modifier
            .absoluteOffset(COMPACT_TIME_MARGIN.dp, (space.height - space.seekHeight - row).dp)
            .height(row.dp)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.CenterStart,
    ) { Text("1:24 / 4:34", color = Color.White, fontSize = 12.sp) }
    Canvas(Modifier.absoluteOffset(8.dp, (space.height - space.seekHeight).dp).size((space.width - 16).dp, space.seekHeight.dp)) {
        val bar = 3.dp.toPx()
        val top = (size.height - bar) / 2
        drawRect(Color.White.copy(alpha = 0.3f), Offset(0f, top), Size(size.width, bar))
        drawRect(Color(0xFFFF0033), Offset(0f, top), Size(size.width * 0.3f, bar))
        drawCircle(Color(0xFFFF0033), 6.dp.toPx(), Offset(size.width * 0.3f, size.height / 2))
    }
}

@Composable
private fun BoxScope.EditorGrid() {
    Canvas(Modifier.matchParentSize()) {
        val line = Color.White.copy(alpha = 0.14f)
        for (column in 1 until VIDEO_GRID_COLUMNS) {
            val x = size.width * column / VIDEO_GRID_COLUMNS
            drawLine(line, Offset(x, 0f), Offset(x, size.height))
        }
        for (row in 1 until VIDEO_GRID_ROWS) {
            val y = size.height * row / VIDEO_GRID_ROWS
            drawLine(line, Offset(0f, y), Offset(size.width, y))
        }
    }
}

/** The four arrows that move the chosen button by one grid line. */
@Composable
internal fun NudgeButtons(
    editor: VideoButtonEditor,
    enabled: Boolean,
) {
    listOf(
        Triple(MegaPlayerIcons.Filled.ChevronLeft, Res.string.video_buttons_left, -1 to 0),
        Triple(MegaPlayerIcons.Outlined.KeyboardArrowUp, Res.string.video_buttons_up, 0 to -1),
        Triple(MegaPlayerIcons.Outlined.KeyboardArrowDown, Res.string.video_buttons_down, 0 to 1),
        Triple(MegaPlayerIcons.Filled.ChevronRight, Res.string.video_buttons_right, 1 to 0),
    ).forEach { (icon, name, step) ->
        IconButton(onClick = { editor.nudge(step.first, step.second) }, enabled = enabled) { Icon(icon, stringResource(name)) }
    }
}

/** The example over the whole screen. On a phone held upright it lies on its side, so that the picture gets the long edge. */
@Composable
internal fun VideoButtonsDialog(
    editor: VideoButtonEditor,
    onClose: () -> Unit,
) = Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val turned = maxWidth < 600.dp && maxHeight > maxWidth
            Column((if (turned) Modifier.onItsSide() else Modifier).fillMaxSize().absolutePadding(12.dp, 12.dp, 12.dp, 4.dp)) {
                VideoButtonsScreen(editor, Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val shown = stringResource(Res.string.video_button_visible)
                    Text(
                        stringResource(editor.selected.label(editor.compact)),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(start = 4.dp, end = 8.dp),
                    )
                    NudgeButtons(editor, enabled = editor.look.visible)
                    ExpressiveSwitch(
                        checked = editor.look.visible,
                        onCheckedChange = { editor.change(editor.look.copy(visible = it)) },
                        modifier = Modifier.padding(horizontal = 8.dp).semantics { contentDescription = shown },
                    )
                    IconButton(onClick = onClose) {
                        Icon(MegaPlayerIcons.Filled.Check, stringResource(Res.string.video_buttons_close_editor))
                    }
                }
            }
        }
    }
}

/** Turned a quarter to the right: as wide as the screen is high. */
private fun Modifier.onItsSide(): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(Constraints.fixed(constraints.maxHeight, constraints.maxWidth))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.placeWithLayer(
                (constraints.maxWidth - placeable.width) / 2,
                (constraints.maxHeight - placeable.height) / 2,
            ) { rotationZ = 90f }
        }
    }
