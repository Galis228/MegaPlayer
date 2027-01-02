package com.megaplayer.android.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megaplayer.android.youtube.YouTubeChapter
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.android.youtube.YouTubeStoryboardLevel
import com.megaplayer.android.youtube.indexAt
import com.megaplayer.shared.playback.sponsorblock.SPONSOR_BLOCK_HIGHLIGHT
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockBehaviors
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import com.megaplayer.shared.ui.settings.sponsorBlockColor
import kotlin.math.abs
import kotlin.math.roundToInt

private val ThumbSize = 14.dp

/** Where the video is and where a finger wants it. Only the small parts that show it read it, not the whole player. */
@Stable
internal class VideoSeekState(
    position: Long,
) {
    var position by mutableLongStateOf(position)
    var duration by mutableLongStateOf(0L)

    /** Of the YouTube video that plays, if it is one. */
    var videoId by mutableStateOf<String?>(null)

    /** Held by a finger on the seek bar. */
    var scrub by mutableStateOf<Long?>(null)

    /** Chosen by a swipe over the picture. */
    var swipe by mutableStateOf<Long?>(null)

    val target: Long? get() = scrub ?: swipe
    val shown: Long get() = target ?: position
    val fraction: Float get() = (shown / duration.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}

/** The parts of the bar from 0 to 1, one for a chapter. */
internal fun barParts(
    chapters: List<YouTubeChapter>,
    duration: Long,
): List<ClosedFloatingPointRange<Float>> {
    if (chapters.size < 2 || duration <= 0) return listOf(0f..1f)
    // Whatever comes before the first chapter belongs to it.
    val edges = listOf(0f) + chapters.drop(1).map { (it.startMs / duration.toFloat()).coerceIn(0f, 1f) } + 1f
    return edges.zipWithNext { from, to -> from..to }
}

/** The seek bar, divided into chapters. Marks on it are the parts known to SponsorBlock, in a colour for each kind. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeekSlider(
    seek: VideoSeekState,
    chapters: List<YouTubeChapter>,
    frames: StoryboardFrames?,
    videoId: String?,
    compact: Boolean,
    onScrub: (Long) -> Unit,
    onScrubbed: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val duration = seek.duration
    val marks =
        if (videoId != null && duration > 0 && Settings.shared.youtubeSponsorBlock && Settings.shared.sponsorBlockShowOnBar) {
            val actions = Settings.shared.sponsorBlockActions
            val colors = Settings.shared.sponsorBlockColors
            val all = YouTubeSponsorBlock.parts[videoId]
            remember(all, actions, colors, duration) {
                val behaviors = sponsorBlockBehaviors(actions)
                all
                    .orEmpty()
                    .filter { behaviors[it.category] != SponsorBlockBehavior.OFF && it.range.last <= duration + 1_000 }
                    // The main moment is painted last: a thin line must not be lost under a part.
                    .sortedBy { it.category == SPONSOR_BLOCK_HIGHLIGHT }
                    .map { it.range to sponsorBlockColor(it.category) }
            }
        } else {
            emptyList()
        }
    val parts = remember(chapters, duration) { barParts(chapters, duration) }
    val accent = if (videoId != null) YouTubeRed else MaterialTheme.colorScheme.primary
    val state = rememberSliderState(value = seek.fraction)
    state.value = seek.fraction
    Box(modifier) {
        Slider(
            state = state,
            onValueChange = { onScrub((it * duration.toDouble()).toLong()) },
            onValueChangeFinished = onScrubbed,
            thumb = { Box(Modifier.size(ThumbSize).background(accent, CircleShape)) },
            track = {
                Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                    val played = seek.fraction
                    val held = if (seek.target != null && parts.size > 1) parts.indexOfLast { it.start <= played } else -1
                    parts.forEachIndexed { index, part ->
                        drawPart(part, index > 0, index < parts.lastIndex, thick = index == held) { fill ->
                            fill(0f, 1f, Color.White.copy(alpha = 0.3f), 0f)
                            fill(0f, played, accent, 0f)
                            marks.forEach { (range, color) ->
                                val minWidth = if (range.first == range.last) 4.dp else 2.dp
                                fill(range.first / duration.toFloat(), range.last / duration.toFloat(), color, minWidth.toPx())
                            }
                        }
                    }
                }
            },
            modifier =
                Modifier.height(28.dp).semantics {
                    contentDescription = "Перемотка"
                    if (chapters.isNotEmpty()) {
                        customActions =
                            listOf(
                                CustomAccessibilityAction("Следующая глава") {
                                    chapters.getOrNull(chapters.indexAt(seek.position) + 1)?.let { onSeek(it.startMs) } != null
                                },
                                CustomAccessibilityAction("Предыдущая глава") {
                                    chapters.getOrNull(chapters.indexAt(seek.position) - 1)?.let { onSeek(it.startMs) } != null
                                },
                            )
                    }
                },
        )
        if (frames != null && seek.scrub != null) {
            SeekPreview(
                seek,
                frames,
                chapters,
                bounds = if (compact) DpSize(152.dp, 86.dp) else DpSize(200.dp, 112.dp),
                modifier =
                    Modifier.layout { measurable, constraints ->
                        val preview = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
                        // It takes no place of its own and stands above the bar, over the finger but inside the screen.
                        layout(constraints.maxWidth, 0) {
                            val radius = (ThumbSize / 2).toPx()
                            val finger = radius + (constraints.maxWidth - radius * 2) * seek.fraction
                            val left = (finger - preview.width / 2f).roundToInt()
                            preview.placeRelative(
                                left.coerceIn(0, (constraints.maxWidth - preview.width).coerceAtLeast(0)),
                                -preview.height - 2.dp.roundToPx(),
                            )
                        }
                    },
            )
        }
    }
}

/** Gives [draw] a way to paint from one place of the whole bar to another, of which only what is in [part] appears. */
private fun DrawScope.drawPart(
    part: ClosedFloatingPointRange<Float>,
    gapBefore: Boolean,
    gapAfter: Boolean,
    thick: Boolean,
    draw: ((from: Float, to: Float, color: Color, minWidth: Float) -> Unit) -> Unit,
) {
    val gap = 1.dp.toPx()
    val left = part.start * size.width + if (gapBefore) gap else 0f
    val right = (part.endInclusive * size.width - if (gapAfter) gap else 0f).coerceAtLeast(left + 1f)
    val height = if (thick) size.height * 2 else size.height
    val top = (size.height - height) / 2
    draw { from, to, color, minWidth ->
        val start = from * size.width
        val end = maxOf(to * size.width, start + minWidth)
        val visibleStart = start.coerceAtLeast(left)
        val visibleEnd = end.coerceAtMost(right)
        if (visibleEnd > visibleStart) drawRect(color, Offset(visibleStart, top), Size(visibleEnd - visibleStart, height))
    }
}

/** The frame at the place a finger wants, with its time and chapter. */
@Composable
internal fun SeekPreview(
    seek: VideoSeekState,
    frames: StoryboardFrames,
    chapters: List<YouTubeChapter>,
    bounds: DpSize,
    modifier: Modifier = Modifier,
    showChange: Boolean = false,
) {
    val frame = remember(frames, bounds) { frames.board.sharp.sizeIn(bounds) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.width(maxOf(frame.width, 120.dp))) {
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.9f))
                .padding(1.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(Color(0xFF202020)),
        ) {
            Canvas(Modifier.size(frame)) { drawFrame(frames.frameAt(seek.shown)) }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier =
                Modifier
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            val change = if (showChange) "  " + signedDuration(seek.shown - seek.position) else ""
            Text(formatDuration(seek.shown) + change, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            chapters.getOrNull(chapters.indexAt(seek.shown))?.let {
                Text(
                    it.title,
                    color = Color.White,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

internal fun signedDuration(ms: Long): String = (if (ms >= 0) "+" else "−") + formatDuration(abs(ms))

private fun YouTubeStoryboardLevel.sizeIn(bounds: DpSize): DpSize {
    val scale = minOf(bounds.width / frameWidth.dp, bounds.height / frameHeight.dp)
    return DpSize(frameWidth.dp * scale, frameHeight.dp * scale)
}
