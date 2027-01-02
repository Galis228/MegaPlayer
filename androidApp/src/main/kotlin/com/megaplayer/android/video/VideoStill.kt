package com.megaplayer.android.video

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.download.YouTubeDownloads

/** The still of the video instead of a black screen, until the player shows its first picture. */
@Composable
internal fun VideoStill(
    player: Player,
    video: YouTubeVideo,
) {
    // A video that plays has a picture, and its still would only flash over it.
    var pictured by remember(player, video.id) { mutableStateOf(player.isPlaying) }
    DisposableEffect(player, video.id) {
        val listener =
            object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    pictured = true
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) pictured = true
                }
            }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    if (pictured) return
    AsyncImage(
        YouTubeDownloads.cover(video.id) ?: video.thumbnail,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize().background(Color.Black),
    )
}
