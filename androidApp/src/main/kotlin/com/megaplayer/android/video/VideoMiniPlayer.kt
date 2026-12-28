package com.megaplayer.android.video

import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil3.compose.AsyncImage
import com.megaplayer.android.extensions.findActivity
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.android.youtube.YouTubeStreams
import com.megaplayer.android.youtube.youTubeVideo
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.delay

/** Whether a video goes on in the bar at the bottom of the app instead of its own screen. */
object VideoMiniPlayer {
    var visible by mutableStateOf(false)
        private set

    fun show() {
        visible = true
    }

    /** Only takes the bar away; the video goes on elsewhere. */
    fun hide() {
        visible = false
    }

    /** Ends the video that is shown in the bar. */
    @OptIn(UnstableApi::class)
    fun close(context: Context) {
        if (!visible) return
        hide()
        VideoPlayerHolder.saveProgress(context)
        VideoPlayerHolder.stop(context)
    }
}

val VideoMiniPlayerHeight = 60.dp

/** The collapsed video: a small picture, its title and the two buttons that matter. */
@OptIn(UnstableApi::class)
@Composable
fun VideoMiniBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val player = VideoPlayerHolder.peek()
    if (player == null || player.mediaItemCount == 0) {
        LaunchedEffect(Unit) { VideoMiniPlayer.hide() }
        return
    }
    var item by remember(player) { mutableStateOf(player.currentMediaItem) }
    var playing by remember(player) { mutableStateOf(player.isPlaying) }
    var progress by remember(player) { mutableFloatStateOf(0f) }

    DisposableEffect(player) {
        val listener =
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    playing = isPlaying
                }

                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    item = mediaItem
                    if (mediaItem == null) VideoMiniPlayer.hide()
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player) {
        var lastSave = System.currentTimeMillis()
        while (true) {
            val duration = player.duration.takeIf { it != C.TIME_UNSET && it > 0 }
            progress = duration?.let { player.currentPosition.toFloat() / it } ?: 0f
            val now = System.currentTimeMillis()
            if (player.isPlaying && now - lastSave > 5_000) {
                VideoPlayerHolder.saveProgress(context)
                lastSave = now
            }
            delay(500)
        }
    }
    KeepPlayingInBackground(player)

    Box(
        modifier
            .fillMaxWidth()
            .height(VideoMiniPlayerHeight)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClickLabel = "Развернуть видео") {
                context.startActivity(
                    Intent(context, VideoPlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                )
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.width(107.dp).fillMaxHeight()) { Picture(player, item, playing) }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    item
                        ?.mediaMetadata
                        ?.title
                        ?.toString()
                        .orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    item?.youTubeVideo?.channel.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = { player.togglePlayback() }) {
                Icon(
                    if (playing) MegaPlayerIcons.Rounded.Pause else MegaPlayerIcons.Rounded.PlayArrow,
                    if (playing) "Пауза" else "Продолжить",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = { VideoMiniPlayer.close(context) }) {
                Icon(MegaPlayerIcons.Outlined.Close, "Закрыть видео", tint = MaterialTheme.colorScheme.onSurface)
            }
        }
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(YouTubeRed),
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Picture(
    player: ExoPlayer,
    item: MediaItem?,
    playing: Boolean,
) {
    if (YouTubeStreams.audioOnly) {
        AsyncImage(
            item?.youTubeVideo?.thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                useController = false
                setShutterBackgroundColor(Color.BLACK)
                setKeepContentOnPlayerReset(true)
                this.player = player
            }
        },
        update = { view ->
            view.keepScreenOn = playing
            if (view.player !== player) view.player = player
        },
        onRelease = { view -> view.player = null },
        modifier = Modifier.fillMaxSize(),
    )
}

/** With the app out of sight only the sound may go on, and only when that is wanted. */
@OptIn(UnstableApi::class)
@Composable
private fun KeepPlayingInBackground(player: ExoPlayer) {
    val context = LocalContext.current

    fun setPicture(on: Boolean) {
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, !on)
                .build()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { setPicture(true) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        // The full player may have taken the video over already.
        if (!VideoMiniPlayer.visible || context.findActivity()?.isChangingConfigurations == true) return@LifecycleEventEffect
        VideoPlayerHolder.saveProgress(context)
        if ((VideoSettings.backgroundPlay(context) || YouTubeStreams.audioOnly) && player.isPlaying) {
            setPicture(false)
        } else {
            player.pause()
        }
    }
}
