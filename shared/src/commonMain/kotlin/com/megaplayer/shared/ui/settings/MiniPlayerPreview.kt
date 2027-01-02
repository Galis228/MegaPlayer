package com.megaplayer.shared.ui.settings

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_preview_artist
import com.megaplayer.shared.generated.resources.settings_preview_song
import com.megaplayer.shared.settings.MiniPlayerButton
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.musicMiniLook
import com.megaplayer.shared.settings.videoMiniLook
import com.megaplayer.shared.ui.components.MiniPlayerBackdrop
import com.megaplayer.shared.ui.components.MiniPlayerButtonState
import com.megaplayer.shared.ui.components.MiniPlayerProgressBar
import com.megaplayer.shared.ui.components.MiniPlayerRow
import com.megaplayer.shared.ui.components.currentSongArtworkShape
import com.megaplayer.shared.ui.components.miniPlayerColors
import com.megaplayer.shared.ui.components.pictureCorner
import com.megaplayer.shared.ui.components.pictureHeight
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

/** The mini player of the open tab over a list, built from the same parts as the real one. */
@Composable
internal fun MiniPlayerSettingsPreview(
    tabs: SettingsPageTabs,
    modifier: Modifier = Modifier,
) {
    SettingsPreviewFrame(176.dp, modifier) {
        Crossfade(tabs.selected, label = "miniPlayerPreview") { tab ->
            Box(Modifier.fillMaxSize()) {
                PreviewList()
                PreviewMiniPlayer(video = tab == VIDEO_MINI_PLAYER, Modifier.align(Alignment.BottomCenter))
            }
        }
    }
}

@Composable
private fun PreviewList() {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(4) { index ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(colors.secondaryContainer))
                Box(
                    Modifier
                        .fillMaxWidth(if (index % 2 == 0) 0.7f else 0.5f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(colors.surfaceContainerHighest),
                )
            }
        }
    }
}

@Composable
private fun PreviewMiniPlayer(
    video: Boolean,
    modifier: Modifier = Modifier,
) {
    val settings = Settings.shared
    val scheme = MaterialTheme.colorScheme
    val look = if (video) settings.videoMiniLook() else settings.musicMiniLook()
    val colors = miniPlayerColors(look)
    val artwork = Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))
    var playing by remember { mutableStateOf(true) }
    var liked by remember { mutableStateOf(false) }
    Box(
        modifier
            .padding(look.marginDp.dp)
            .fillMaxWidth()
            .height(look.heightDp.dp)
            .clip(RoundedCornerShape(look.cornerDp.dp))
            .background(colors.container),
    ) {
        MiniPlayerBackdrop(look, listOf(scheme.primary, scheme.tertiary)) { backdrop ->
            Box(
                backdrop
                    .graphicsLayer {
                        scaleX = 1.3f
                        scaleY = 1.3f
                    }.blur(24.dp)
                    .background(artwork),
            )
        }
        MiniPlayerProgressBar(look, colors.progress) { 0.4f }
        MiniPlayerRow(
            look = look,
            colors = colors,
            title = stringResource(Res.string.settings_preview_song),
            subtitle = stringResource(Res.string.settings_preview_artist),
            state = MiniPlayerButtonState(playing = playing, liked = liked),
            onButton = {
                if (it == MiniPlayerButton.PLAY) playing = !playing
                if (it == MiniPlayerButton.LIKE) liked = !liked
            },
            pictureWidth = if (video) (look.pictureHeight * 16 / 9).coerceAtMost(120.dp) else look.pictureHeight,
        ) {
            val cookie = !video && settings.expressiveMiniPlayerCookieArtwork
            val shape = if (cookie) currentSongArtworkShape() else RoundedCornerShape(look.pictureCorner)
            Box(Modifier.fillMaxSize().clip(shape).background(artwork), contentAlignment = Alignment.Center) {
                Icon(
                    if (video) MegaPlayerIcons.Outlined.SmartDisplay else MegaPlayerIcons.Outlined.MusicNote,
                    contentDescription = null,
                    tint = scheme.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}
