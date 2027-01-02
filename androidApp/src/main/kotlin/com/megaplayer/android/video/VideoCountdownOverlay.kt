package com.megaplayer.android.video

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import coil3.compose.AsyncImage
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.OutlinedButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons

/** Covers the finished video and says what comes next and when. */
@Composable
internal fun VideoCountdownOverlay(
    left: VideoCountdown.Left,
    next: MediaItem,
    compact: Boolean,
    onCancel: () -> Unit,
    onNow: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.8f))
                // Taps belong to this and not to the player under it; pulling the page down still works.
                .pointerInput(Unit) { detectTapGestures {} },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp),
            // Where all of it fits, a pull must reach the page under it.
            modifier =
                Modifier
                    .verticalScroll(
                        scroll,
                        enabled = scroll.maxValue in 1..<Int.MAX_VALUE,
                    ).padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 560.dp),
            ) {
                NextPicture(next, Modifier.width(if (compact) 112.dp else 200.dp).aspectRatio(16f / 9f))
                Column(Modifier.weight(1f, fill = false)) {
                    Text(
                        "Следующее видео",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(
                        next.mediaMetadata.title
                            ?.toString()
                            .orEmpty(),
                        color = Color.White,
                        style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val channel = next.youTubeVideo?.channel.orEmpty()
                    if (channel.isNotBlank()) {
                        Text(
                            channel,
                            color = Color.White.copy(alpha = 0.75f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                CountdownRing(left)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                OutlinedButton(onClick = onCancel, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                    Text("Отмена")
                }
                Button(onClick = onNow) { Text("Смотреть сейчас") }
            }
        }
        // The button of the player is covered.
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(AbsoluteAlignment.TopLeft).then(if (compact) Modifier else Modifier.safeDrawingPadding()),
        ) {
            Icon(
                if (compact) MegaPlayerIcons.Rounded.KeyboardArrowDown else MegaPlayerIcons.AutoMirrored.Filled.ArrowBack,
                contentDescription = if (compact) "Свернуть" else "Назад",
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun CountdownRing(left: VideoCountdown.Left) {
    val progress by animateFloatAsState(
        left.seconds / left.total.toFloat(),
        tween(durationMillis = 900, easing = LinearEasing),
        label = "countdown",
    )
    // Spoken every second it would drown out the buttons.
    Box(Modifier.size(48.dp).clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { progress },
            color = Color.White,
            trackColor = Color.White.copy(alpha = 0.25f),
            modifier = Modifier.size(48.dp),
        )
        Text("${left.seconds}", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun NextPicture(
    next: MediaItem,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val shape = modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.12f))
    val video = next.youTubeVideo
    if (video != null) {
        AsyncImage(
            YouTubeDownloads.cover(video.id) ?: video.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = shape,
        )
        return
    }
    val uri = next.localConfiguration?.uri
    val bitmap by produceState<Bitmap?>(null, uri) { value = uri?.let { videoThumbnail(context, it) } }
    Box(shape) {
        bitmap?.let { Image(it.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}
