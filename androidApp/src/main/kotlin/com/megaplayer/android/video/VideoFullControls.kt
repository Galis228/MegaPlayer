@file:kotlin.OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.android.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megaplayer.shared.settings.COMPACT_SEEK_HEIGHT
import com.megaplayer.shared.settings.COMPACT_TIME_HEIGHT
import com.megaplayer.shared.settings.COMPACT_TIME_MARGIN
import com.megaplayer.shared.settings.VIDEO_ROW_MARGIN
import com.megaplayer.shared.settings.VideoButton
import com.megaplayer.shared.settings.VideoButtonLayout
import com.megaplayer.shared.settings.VideoButtonRow
import com.megaplayer.shared.settings.VideoButtonSpace
import com.megaplayer.shared.settings.VideoEdges
import com.megaplayer.shared.settings.arrange
import com.megaplayer.shared.settings.compactTimeEnd
import com.megaplayer.shared.settings.rowHeight
import com.megaplayer.shared.settings.seekBottom
import com.megaplayer.shared.settings.titleSpan
import kotlin.math.roundToInt

/** The space that the text and the seek bar usually need, until they are measured. */
private const val USUAL_SEEK_HEIGHT = 52f

/**
 * The title, the seek bar and the buttons over a video in full screen, each at the place that [layout] gives it.
 * Only the [present] buttons mean something for this video. [besidePreview] hides what a frame would cover while seeking.
 */
@Composable
internal fun FullControls(
    layout: VideoButtonLayout,
    present: Set<VideoButton>,
    title: String,
    sleepLabel: String?,
    besidePreview: Modifier,
    seekBar: @Composable () -> Unit,
    button: @Composable (VideoButton, size: Dp) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
    var seekHeight by remember { mutableFloatStateOf(USUAL_SEEK_HEIGHT) }
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.edges()
    val navigation = WindowInsets.navigationBars.edges()
    val cutout = WindowInsets.displayCutout.edges()
    val bars = VideoEdges(navigation.left, status.top, navigation.right, navigation.bottom)
    val space =
        VideoButtonSpace(
            width = maxWidth.value,
            height = maxHeight.value,
            bars = bars,
            safe =
                VideoEdges(
                    maxOf(bars.left, cutout.left),
                    maxOf(bars.top, cutout.top),
                    maxOf(bars.right, cutout.right),
                    maxOf(bars.bottom, cutout.bottom),
                ),
            seekHeight = seekHeight,
        )
    val boxes = remember(layout, present, space) { layout.arrange(present, space) }

    val titleSpan = layout.titleSpan(present, boxes, space)
    val rowTop = space.bars.top + VIDEO_ROW_MARGIN
    val rowHeight = layout.rowHeight(VideoButtonRow.TOP, present, space).coerceAtLeast(VideoButton.SPEED.baseSize)
    Column(
        Modifier
            .absoluteOffset(titleSpan.start.dp, 0.dp)
            .width((titleSpan.endInclusive - titleSpan.start).dp)
            .layout { measurable, constraints ->
                val text = measurable.measure(constraints.copy(minHeight = 0))
                // In the middle of the row, but never over the edge of the screen when the letters are large.
                val top = ((rowTop + rowHeight / 2).dp.toPx() - text.height / 2f).roundToInt().coerceAtLeast(0)
                layout(text.width, top + text.height) { text.place(0, top) }
            }.then(besidePreview),
    ) {
        Text(title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        sleepLabel?.let { Text("Сон: $it", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1) }
    }

    Column(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .absolutePadding(
                left = (space.bars.left + 16f).dp,
                right = (space.bars.right + 16f).dp,
                bottom = (space.height - layout.seekBottom(present, space)).coerceAtLeast(0f).dp,
            ).onSizeChanged { seekHeight = with(density) { it.height.toDp().value } },
    ) { seekBar() }

    boxes.forEach { (which, box) ->
        key(which) {
            val beside = if (which.row == VideoButtonRow.BOTTOM && layout[which].place == null) Modifier else besidePreview
            Box(Modifier.absoluteOffset(box.left.dp, box.top.dp).then(beside)) { button(which, box.size.dp) }
        }
    }
}

/** The same over a small picture above the video's page, where the seek bar lies at the edge and [time] stands beside the lower buttons. */
@Composable
internal fun CompactControls(
    layout: VideoButtonLayout,
    present: Set<VideoButton>,
    besidePreview: Modifier,
    time: @Composable RowScope.() -> Unit,
    seekBar: @Composable () -> Unit,
    button: @Composable (VideoButton, size: Dp) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
    var seekHeight by remember { mutableFloatStateOf(COMPACT_SEEK_HEIGHT) }
    val density = LocalDensity.current
    val space = VideoButtonSpace(maxWidth.value, maxHeight.value, seekHeight = seekHeight, compact = true)
    val boxes = remember(layout, present, space) { layout.arrange(present, space) }
    val timeHeight = layout.rowHeight(VideoButtonRow.BOTTOM, present, space).coerceAtLeast(COMPACT_TIME_HEIGHT)
    val timeEnd = compactTimeEnd(layout, boxes, space)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .absoluteOffset(COMPACT_TIME_MARGIN.dp, (space.height - seekHeight - timeHeight).dp)
                .size((timeEnd - COMPACT_TIME_MARGIN).coerceAtLeast(0f).dp, timeHeight.dp)
                .then(besidePreview),
        content = time,
    )
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .onSizeChanged { seekHeight = with(density) { it.height.toDp().value } },
    ) { seekBar() }
    boxes.forEach { (which, box) ->
        key(which) {
            Box(Modifier.absoluteOffset(box.left.dp, box.top.dp).then(besidePreview)) { button(which, box.size.dp) }
        }
    }
}

@Composable
private fun WindowInsets.edges(): VideoEdges {
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    return with(density) {
        VideoEdges(
            getLeft(density, direction).toDp().value,
            getTop(density).toDp().value,
            getRight(density, direction).toDp().value,
            getBottom(density).toDp().value,
        )
    }
}

/** Says by itself that the video has stopped to load, when no play button is there to say it. */
@Composable
internal fun VideoLoading(modifier: Modifier = Modifier) =
    Box(
        modifier
            .size(72.dp)
            // The dark circle keeps it visible over a bright picture.
            .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            .semantics { contentDescription = "Видео загружается" },
        contentAlignment = Alignment.Center,
    ) { LoadingIndicator(color = Color.White, modifier = Modifier.size(48.dp)) }

/** The same in the small window and in the collapsed player, where the picture may be drawn much smaller than it is. */
@Composable
internal fun SmallPictureLoading() =
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val size = (minOf(maxWidth, maxHeight) * 0.4f).coerceIn(20.dp, 120.dp)
        Box(
            Modifier.size(size).background(Color.Black.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { LoadingIndicator(color = Color.White, modifier = Modifier.size(size * 0.7f)) }
    }
