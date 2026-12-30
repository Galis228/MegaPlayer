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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.audio_quality_auto
import com.megaplayer.shared.generated.resources.settings_video_preview_countdown
import com.megaplayer.shared.generated.resources.settings_video_preview_next
import com.megaplayer.shared.generated.resources.settings_video_preview_nothing
import com.megaplayer.shared.generated.resources.settings_video_preview_quality
import com.megaplayer.shared.generated.resources.settings_video_preview_skip
import com.megaplayer.shared.generated.resources.settings_video_preview_skipped
import com.megaplayer.shared.generated.resources.settings_video_preview_stop
import com.megaplayer.shared.playback.sponsorblock.chosenSponsorBlockCategories
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockAction
import com.megaplayer.shared.settings.VideoResizeMode
import org.jetbrains.compose.resources.stringResource

/** How a kind of marked part is painted on the seek bar. */
fun sponsorBlockColor(category: String): Color =
    when (category) {
        "sponsor" -> Color(0xFF1FC46A)
        "selfpromo" -> Color(0xFFE8D33C)
        "interaction" -> Color(0xFFD56BFF)
        "intro" -> Color(0xFF00C9D6)
        "outro" -> Color(0xFF5560FF)
        "preview" -> Color(0xFF3C8CFF)
        "filler" -> Color(0xFF8A6CFF)
        else -> Color(0xFFFF9A3C)
    }

/** Where the parts are in the example: start and length in percent. */
private val sampleParts =
    listOf(
        Triple("intro", 0, 5),
        Triple("sponsor", 12, 12),
        Triple("selfpromo", 30, 6),
        Triple("filler", 42, 8),
        Triple("interaction", 56, 4),
        Triple("music_offtopic", 66, 7),
        Triple("preview", 78, 5),
        Triple("outro", 91, 9),
    )

/** A drawn picture instead of a real video: sky, sun and hills. */
internal fun DrawScope.drawSampleScene(size: Size = this.size) {
    drawRect(
        Brush.verticalGradient(0f to Color(0xFF27405F), 0.38f to Color(0xFF7B86A0), 0.6f to Color(0xFFD7A884), endY = size.height),
        size = size,
    )
    drawCircle(Color(0xFFFFDFAE), size.height * 0.1f, Offset(size.width * 0.68f, size.height * 0.45f))

    fun hills(
        color: Color,
        vararg heights: Float,
    ) {
        val path = Path()
        path.moveTo(0f, size.height)
        heights.forEachIndexed { index, height -> path.lineTo(size.width * index / (heights.size - 1), size.height * height) }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(path, color)
    }
    hills(Color(0xFF39465C), 0.7f, 0.5f, 0.66f, 0.48f, 0.68f, 0.56f)
    hills(Color(0xFF1D2736), 0.82f, 0.74f, 0.86f, 0.7f, 0.84f, 0.76f)
}

@Composable
internal fun PreviewPill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.background(Color.Black.copy(alpha = 0.65f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** An example of the player that follows the settings of the page. */
@Composable
internal fun VideoSettingsPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val auto = stringResource(Res.string.audio_quality_auto)
    val chosen = if (settings.youtubeSponsorBlock) chosenSponsorBlockCategories() else emptySet()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(126.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
        ) {
            val resize = settings.videoResizeMode
            Canvas(Modifier.fillMaxSize()) {
                val left = if (resize == VideoResizeMode.FIT) size.width * 0.21f else 0f
                val width = size.width - left * 2
                // Cut at the edges, squeezed, or whole with bars at the sides.
                val height = if (resize == VideoResizeMode.ZOOM) size.height * 1.6f else size.height
                clipRect(left, 0f, left + width, size.height) {
                    translate(left, (size.height - height) / 2) { drawSampleScene(Size(width, height)) }
                }
            }
            PreviewPill(speedLabel(settings.videoDefaultSpeed), Modifier.align(Alignment.TopStart).padding(8.dp))
            PreviewPill(
                stringResource(
                    Res.string.settings_video_preview_quality,
                    settings.videoQualityWifi.takeIf { it > 0 }?.let { "${it}p" } ?: auto,
                    settings.videoQualityMobile.takeIf { it > 0 }?.let { "${it}p" } ?: auto,
                ),
                Modifier.align(Alignment.TopEnd).padding(8.dp),
            )
            val notice =
                when {
                    chosen.isEmpty() -> {
                        null
                    }

                    settings.sponsorBlockAction == SponsorBlockAction.BUTTON -> {
                        Res.string.settings_video_preview_skip
                    }

                    settings.sponsorBlockAction == SponsorBlockAction.AUTO && settings.sponsorBlockUndoSeconds > 0 -> {
                        Res.string.settings_video_preview_skipped
                    }

                    else -> {
                        null
                    }
                }
            notice?.let { PreviewPill(stringResource(it), Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 20.dp)) }
            val shown = if (settings.sponsorBlockShowOnBar) sampleParts.filter { it.first in chosen } else emptyList()
            Canvas(
                Modifier
                    .align(
                        Alignment.BottomCenter,
                    ).padding(horizontal = 10.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            ) {
                drawRect(Color.White.copy(alpha = 0.3f))
                drawRect(Color(0xFFFF0033), size = Size(size.width * 0.1f, size.height))
                shown.forEach { (category, start, length) ->
                    drawRect(
                        sponsorBlockColor(category),
                        Offset(size.width * start / 100, 0f),
                        Size(size.width * length / 100, size.height),
                    )
                }
            }
        }
        if (chosen.isEmpty()) {
            Text(stringResource(Res.string.settings_video_preview_nothing), style = MaterialTheme.typography.labelMedium)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                sampleParts.filter { it.first in chosen }.forEach { (category) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.size(8.dp).background(sponsorBlockColor(category), CircleShape))
                        Text(sponsorBlockLabel(category), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Text(
            when {
                !settings.videoAutoplayNext -> {
                    stringResource(Res.string.settings_video_preview_stop)
                }

                settings.videoNextCountdownSeconds > 0 -> {
                    stringResource(Res.string.settings_video_preview_countdown, settings.videoNextCountdownSeconds.toString())
                }

                else -> {
                    stringResource(Res.string.settings_video_preview_next)
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
