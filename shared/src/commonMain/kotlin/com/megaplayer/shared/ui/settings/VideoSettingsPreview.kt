package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.megaplayer.shared.generated.resources.settings_video_preview_quality
import com.megaplayer.shared.generated.resources.settings_video_preview_stop
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VideoResizeMode
import org.jetbrains.compose.resources.stringResource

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
            Canvas(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
            ) {
                drawRect(Color.White.copy(alpha = 0.3f))
                drawRect(Color(0xFFFF0033), size = Size(size.width * 0.1f, size.height))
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
