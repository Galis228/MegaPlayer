package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_sponsorblock_preview_highlight
import com.megaplayer.shared.generated.resources.settings_video_preview_nothing
import com.megaplayer.shared.generated.resources.settings_video_preview_skip
import com.megaplayer.shared.generated.resources.settings_video_preview_skipped
import com.megaplayer.shared.playback.sponsorblock.SPONSOR_BLOCK_HIGHLIGHT
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockPart
import com.megaplayer.shared.playback.sponsorblock.lengthWithout
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockBehaviors
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockColors
import com.megaplayer.shared.playback.sponsorblock.toLeave
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import org.jetbrains.compose.resources.stringResource

/** How a kind of marked part is painted on the seek bar. */
fun sponsorBlockColor(category: String): Color = Color(0xFF000000.toInt() or sponsorBlockColors().getValue(category))

private const val SAMPLE_LENGTH_MS = 750_000L

private fun samplePart(
    category: String,
    startPercent: Int,
    lengthPercent: Int,
): SponsorBlockPart {
    val start = SAMPLE_LENGTH_MS * startPercent / 100
    return SponsorBlockPart(start..start + SAMPLE_LENGTH_MS * lengthPercent / 100, category)
}

private val sampleParts =
    listOf(
        samplePart("hook", 0, 4),
        samplePart("intro", 5, 5),
        samplePart("sponsor", 13, 12),
        samplePart("selfpromo", 30, 6),
        samplePart("filler", 40, 8),
        samplePart(SPONSOR_BLOCK_HIGHLIGHT, 52, 0),
        samplePart("interaction", 57, 4),
        samplePart("music_offtopic", 66, 7),
        samplePart("preview", 78, 5),
        samplePart("outro", 91, 9),
    )

private fun sampleTime(ms: Long): String = "${ms / 60_000}:${(ms / 1000 % 60).toString().padStart(2, '0')}"

/** An example of the seek bar and the buttons over a video. */
@Composable
internal fun SponsorBlockPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val behaviors = sponsorBlockBehaviors()
    val chosen = sampleParts.filter { settings.youtubeSponsorBlock && behaviors[it.category] != SponsorBlockBehavior.OFF }
    val left = chosen.toLeave(behaviors, settings.sponsorBlockShortestSeconds * 1_000L)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(126.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawSampleScene() }
            val length = sampleTime(SAMPLE_LENGTH_MS)
            val realLength = sampleTime(left.lengthWithout(SAMPLE_LENGTH_MS))
            PreviewPill(
                if (settings.sponsorBlockShowRealLength && left.isNotEmpty()) "$length ($realLength)" else length,
                Modifier.align(Alignment.TopStart).padding(8.dp),
            )
            val notices =
                buildList {
                    if (left.any { it.behavior == SponsorBlockBehavior.BUTTON }) {
                        add(stringResource(Res.string.settings_video_preview_skip) to settings.sponsorBlockSmallButton)
                    }
                    if (left.any { it.behavior != SponsorBlockBehavior.BUTTON } && settings.sponsorBlockUndoSeconds > 0) {
                        add(stringResource(Res.string.settings_video_preview_skipped) to false)
                    }
                    if (chosen.any { it.category == SPONSOR_BLOCK_HIGHLIGHT && behaviors[it.category] == SponsorBlockBehavior.BUTTON }) {
                        add(stringResource(Res.string.settings_sponsorblock_preview_highlight) to false)
                    }
                }
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // More would not fit over the picture with a large font.
                notices.take(2).forEach { (text, small) ->
                    Text(
                        text,
                        color = Color.White,
                        style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge,
                        modifier =
                            Modifier
                                .background(Color.Black.copy(alpha = 0.65f), CircleShape)
                                .padding(horizontal = if (small) 8.dp else 12.dp, vertical = if (small) 2.dp else 5.dp),
                    )
                }
            }
            val marks = if (settings.sponsorBlockShowOnBar) chosen.map { it to sponsorBlockColor(it.category) } else emptyList()
            Canvas(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            ) {
                drawRect(Color.White.copy(alpha = 0.3f))
                marks.forEach { (part, color) ->
                    val start = size.width * part.range.first / SAMPLE_LENGTH_MS
                    val width = size.width * (part.range.last - part.range.first) / SAMPLE_LENGTH_MS
                    drawRect(color, Offset(start, 0f), Size(width.coerceAtLeast(3.dp.toPx()), size.height))
                }
            }
        }
        if (chosen.isEmpty()) {
            Text(stringResource(Res.string.settings_video_preview_nothing), style = MaterialTheme.typography.labelMedium)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                chosen.forEach { part ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(8.dp).background(sponsorBlockColor(part.category), CircleShape))
                        Text(sponsorBlockLabel(part.category), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}
