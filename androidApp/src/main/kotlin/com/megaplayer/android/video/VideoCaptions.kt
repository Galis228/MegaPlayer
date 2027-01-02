package com.megaplayer.android.video

import android.graphics.Typeface
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.megaplayer.shared.settings.CaptionEdge
import com.megaplayer.shared.settings.CaptionPosition
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.captions.rememberCaptionLook

/** The offset that captions had before it could be chosen; the other places were made for it. */
private const val USUAL_OFFSET = 24

/** Subtitles of a YouTube video at the chosen edge, out of the way of the buttons while those are shown. */
@Composable
internal fun BoxScope.VideoCaptions(
    videoId: String,
    player: Player,
    compact: Boolean,
    buttonsShown: Boolean,
    /** What the rows of buttons take beyond their usual height. */
    extraTop: Dp = 0.dp,
    extraBottom: Dp = 0.dp,
) {
    val chosen = Settings.shared.captionsOffsetDp.coerceAtLeast(0)
    // The small picture has less room at its edges.
    val offset = if (compact) (chosen * 10f / USUAL_OFFSET).dp else chosen.dp
    val place =
        if (Settings.shared.captionsPosition == CaptionPosition.TOP) {
            val buttons = if (compact) 56.dp else 72.dp + extraTop
            Modifier
                .align(Alignment.TopCenter)
                .then(if (compact) Modifier else Modifier.statusBarsPadding())
                .padding(top = if (buttonsShown) maxOf(buttons, offset) else offset)
        } else {
            val buttons = if (compact) 66.dp else 126.dp + extraBottom
            Modifier
                .align(Alignment.BottomCenter)
                .then(if (compact) Modifier else Modifier.navigationBarsPadding())
                .padding(bottom = if (buttonsShown) maxOf(buttons, offset) else offset)
        }
    CaptionsOverlay(videoId, player, fontSize = if (compact) 14.sp else 18.sp, modifier = place.padding(horizontal = 16.dp))
}

/** The same over a short video, between its title and the switch on top. */
@Composable
internal fun BoxScope.ShortCaptions(
    videoId: String,
    player: Player,
    bottomInset: Dp,
) {
    val offset = Settings.shared.captionsOffsetDp.coerceAtLeast(0)
    val place =
        if (Settings.shared.captionsPosition == CaptionPosition.TOP) {
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = (64 + offset).dp)
        } else {
            Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset + (150 - USUAL_OFFSET + offset).dp)
        }
    CaptionsOverlay(videoId, player, fontSize = 16.sp, modifier = place.padding(start = 14.dp, end = 76.dp))
}

/** Gives subtitles of a file on the phone, which [view] draws, the look of the others. */
@UnstableApi
@Composable
internal fun FileCaptionLook(
    view: PlayerView,
    player: Player,
) {
    val look = rememberCaptionLook()
    val weight = if (look.bold) FontWeight.Bold else FontWeight.Normal
    val typeface = LocalFontFamilyResolver.current.resolve(look.font ?: FontFamily.Default, weight).value as? Typeface
    val offset = Settings.shared.captionsOffsetDp
    val height = LocalConfiguration.current.screenHeightDp.coerceAtLeast(1)
    LaunchedEffect(view, look, typeface, offset, height) {
        val subtitles = view.subtitleView ?: return@LaunchedEffect
        subtitles.setStyle(
            CaptionStyleCompat(
                look.textColor.toArgb(),
                look.background.toArgb(),
                Color.Transparent.toArgb(),
                when (look.edge) {
                    CaptionEdge.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
                    CaptionEdge.SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
                    CaptionEdge.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
                },
                look.edgeColor.toArgb(),
                typeface,
            ),
        )
        subtitles.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * look.scale)
        subtitles.setBottomPaddingFraction(
            (SubtitleView.DEFAULT_BOTTOM_PADDING_FRACTION + (offset - USUAL_OFFSET) / height.toFloat()).coerceIn(0f, 0.6f),
        )
    }
    if (Settings.shared.captionsPosition != CaptionPosition.TOP) return
    DisposableEffect(view, player, offset, height) {
        fun show(cues: List<Cue>) {
            view.subtitleView?.setCues(cues.map { it.atTop(offset / height.toFloat()) })
        }
        // The view has listened to the player for longer, so this one has the last word.
        val listener =
            object : Player.Listener {
                override fun onCues(cueGroup: CueGroup) = show(cueGroup.cues)
            }
        player.addListener(listener)
        show(player.currentCues.cues)
        onDispose {
            player.removeListener(listener)
            view.subtitleView?.setCues(player.currentCues.cues)
        }
    }
}

/** Pictures of text keep the place they were drawn for. */
@UnstableApi
private fun Cue.atTop(fraction: Float): Cue =
    if (bitmap != null) {
        this
    } else {
        buildUpon()
            .setLine(fraction.coerceIn(0f, 0.6f), Cue.LINE_TYPE_FRACTION)
            .setLineAnchor(Cue.ANCHOR_TYPE_START)
            .build()
    }
