package com.megaplayer.android.video

import androidx.annotation.OptIn
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.megaplayer.android.youtube.YouTubeSponsorBlock
import com.megaplayer.shared.settings.Settings
import kotlinx.coroutines.delay

/** A button about marked parts that stands over the video. */
internal enum class SponsorBlockOffer { SKIP, UNDO, DRAFT, HIGHLIGHT }

private const val HIGHLIGHT_SECONDS = 5

internal fun sponsorBlockKindName(category: String): String =
    when (category) {
        "sponsor" -> "Реклама"
        "selfpromo" -> "Самореклама"
        "interaction" -> "Просьбы о лайке"
        "intro" -> "Заставка"
        "outro" -> "Концовка"
        "preview" -> "Пересказ"
        "hook" -> "Зазывание в начале"
        "filler" -> "Отступления"
        "music_offtopic" -> "Без музыки"
        else -> "Главный момент"
    }

/** Forgets the last skip in time even while the player is small and shows no buttons. */
@Composable
internal fun SponsorBlockUndoTimer() {
    val skipped = YouTubeSponsorBlock.lastSkip
    LaunchedEffect(skipped) {
        if (skipped != null) {
            delay(Settings.shared.sponsorBlockUndoSeconds * 1_000L)
            YouTubeSponsorBlock.forgetUndo()
        }
    }
}

/** Which button to show now. Those that hid themselves come back with the [buttonsShown] of the player. */
@Composable
internal fun rememberSponsorBlockOffer(
    videoId: String?,
    buttonsShown: Boolean,
): SponsorBlockOffer? {
    val settings = Settings.shared
    val skipped = YouTubeSponsorBlock.lastSkip?.takeIf { it.videoId == videoId }
    val offered = YouTubeSponsorBlock.offered?.takeIf { it.videoId == videoId }
    val highlight = YouTubeSponsorBlock.highlight?.takeIf { it.videoId == videoId }
    val buttonSeconds = settings.sponsorBlockButtonSeconds
    val offerIsNew = isNew(offered, buttonSeconds)
    val highlightIsNew = isNew(highlight, buttonSeconds.takeIf { it > 0 } ?: HIGHLIGHT_SECONDS)
    return when {
        offered != null && (offerIsNew || buttonsShown) -> SponsorBlockOffer.SKIP

        skipped != null -> SponsorBlockOffer.UNDO

        buttonsShown && videoId != null && SponsorBlockMarking.hasDraft(videoId) -> SponsorBlockOffer.DRAFT

        // The offer to start over is more useful when a video goes on from the middle.
        highlight != null && VideoPlayback.resumedFrom == null && (highlightIsNew || buttonsShown) -> SponsorBlockOffer.HIGHLIGHT

        else -> null
    }
}

/** True for [seconds] after [thing] has changed; always with zero. */
@Composable
private fun isNew(
    thing: Any?,
    seconds: Int,
): Boolean {
    var fresh by remember(thing) { mutableStateOf(true) }
    LaunchedEffect(thing, seconds) {
        if (thing != null && seconds > 0) {
            delay(seconds * 1_000L)
            fresh = false
        }
    }
    return fresh
}

@OptIn(UnstableApi::class)
@Composable
internal fun SponsorBlockNotice(
    offer: SponsorBlockOffer,
    player: ExoPlayer,
    modifier: Modifier,
    onOpenMarks: () -> Unit,
) {
    when (offer) {
        SponsorBlockOffer.SKIP -> {
            val skip = YouTubeSponsorBlock.offered ?: return
            val kind =
                YouTubeSponsorBlock.parts[skip.videoId]
                    ?.firstOrNull { it.range.first == skip.segment.first }
                    ?.let { sponsorBlockKindName(it.category) }
                    ?: "Отмеченная вставка"
            NoticePill(kind, "Пропустить", Settings.shared.sponsorBlockSmallButton, modifier) { YouTubeSponsorBlock.skipOffered(player) }
        }

        SponsorBlockOffer.UNDO -> {
            NoticePill("Вставка пропущена", "Вернуть", small = false, modifier) { YouTubeSponsorBlock.undo(player) }
        }

        SponsorBlockOffer.DRAFT -> {
            NoticePill("Своя отметка", "Открыть", small = false, modifier, onOpenMarks)
        }

        SponsorBlockOffer.HIGHLIGHT -> {
            NoticePill(null, "К главному моменту", small = false, modifier) { YouTubeSponsorBlock.goToHighlight(player) }
        }
    }
}

/** A line with one answer. It looks low but takes a press from 48 dp around it. */
@Composable
private fun NoticePill(
    text: String?,
    button: String,
    small: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val presses = remember { MutableInteractionSource() }
    Box(modifier.height(32.dp), contentAlignment = Alignment.Center) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .requiredHeight(48.dp)
                    .widthIn(min = 48.dp)
                    .clickable(presses, indication = null, role = Role.Button, onClick = onClick)
                    .semantics { if (small && text != null) contentDescription = "$button: $text" },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = if (small) 0.5f else 0.7f))
                        .indication(presses, LocalIndication.current)
                        .heightIn(min = if (small) 24.dp else 32.dp)
                        .padding(horizontal = if (small) 10.dp else 14.dp),
            ) {
                val style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall
                if (text != null && !small) {
                    Text(
                        text,
                        color = Color.White,
                        style = style,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Text(
                    button,
                    color = Color.White,
                    style = style,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The length of the video without the parts that are skipped, beside the usual one. */
@Composable
internal fun RealLength(
    seek: VideoSeekState,
    fontSize: TextUnit,
) {
    val videoId = seek.videoId ?: return
    if (!Settings.shared.sponsorBlockShowRealLength) return
    val length = formatDuration(YouTubeSponsorBlock.realLength(videoId, seek.duration) ?: return)
    Text(
        " ($length)",
        color = Color.White.copy(alpha = 0.8f),
        fontSize = fontSize,
        modifier = Modifier.semantics { contentDescription = "Без вставок $length" },
    )
}
