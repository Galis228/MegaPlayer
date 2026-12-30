package com.megaplayer.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.add_to_playlist
import com.megaplayer.shared.generated.resources.add_to_queue
import com.megaplayer.shared.generated.resources.gestures_action_download
import com.megaplayer.shared.generated.resources.gestures_action_like
import com.megaplayer.shared.generated.resources.play_next
import com.megaplayer.shared.generated.resources.remove_from_playlist
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SongSwipeAction
import com.megaplayer.shared.ui.LocalIsTv
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.theme.gridCellShape
import me.saket.swipe.SwipeAction
import me.saket.swipe.SwipeableActionsBox
import me.saket.swipe.rememberSwipeableActionsState
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.sign

/** Shape of the row being swiped. Grouped lists override it because it depends on the row's position. */
internal val LocalSwipeRowShape = compositionLocalOf<Shape> { gridCellShape() }

/** Color a row without its own background paints while it is swiped, so the action does not show through it. */
internal val LocalSwipeRowColor = compositionLocalOf { Color.Transparent }

/** What a swiped row can offer; [remove] stands for taking the song out of the open playlist. */
private class RowAction(
    val icon: ImageVector,
    val label: String,
    val remove: Boolean = false,
)

@Composable
private fun rowAction(action: SongSwipeAction): RowAction? =
    when (action) {
        SongSwipeAction.NONE -> {
            null
        }

        SongSwipeAction.PLAY_NEXT -> {
            RowAction(MegaPlayerIcons.AutoMirrored.Filled.PlaylistPlay, stringResource(Res.string.play_next))
        }

        SongSwipeAction.QUEUE -> {
            RowAction(MegaPlayerIcons.AutoMirrored.Filled.QueueMusic, stringResource(Res.string.add_to_queue))
        }

        SongSwipeAction.LIKE -> {
            RowAction(MegaPlayerIcons.Outlined.FavoriteBorder, stringResource(Res.string.gestures_action_like))
        }

        SongSwipeAction.DOWNLOAD -> {
            RowAction(MegaPlayerIcons.Outlined.Download, stringResource(Res.string.gestures_action_download))
        }

        SongSwipeAction.PLAYLIST -> {
            RowAction(MegaPlayerIcons.AutoMirrored.Filled.PlaylistAdd, stringResource(Res.string.add_to_playlist))
        }
    }

/**
 * Swiping towards the end runs [startAction], towards the start [endAction], or [onRemove] when it is given.
 * A side without an action does not move.
 */
@Composable
fun SwipeGestureHandler(
    startAction: SongSwipeAction,
    endAction: SongSwipeAction,
    onAction: (SongSwipeAction) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    threshold: Dp = Settings.shared.songSwipeThresholdDp.dp,
    onRemove: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // A remote cannot swipe, and changing containers when selection starts would drop the row's focus.
    val hasAction = startAction != SongSwipeAction.NONE || endAction != SongSwipeAction.NONE || onRemove != null
    if (!enabled || !hasAction || LocalIsTv.current) {
        Box(modifier) { content() }
        return
    }

    val inheritedFeedback = LocalHapticFeedback.current
    val haptics = rememberMegaPlayerHaptics()
    val thresholdHaptics =
        remember(haptics) {
            object : HapticFeedback {
                override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                    haptics.perform(HapticEvent.DRAG_SNAP)
                }
            }
        }
    val start = rowAction(startAction)
    val end =
        if (onRemove != null) {
            RowAction(MegaPlayerIcons.Outlined.Delete, stringResource(Res.string.remove_from_playlist), remove = true)
        } else {
            rowAction(endAction)
        }
    val currentOnAction by rememberUpdatedState(onAction)
    val currentOnRemove by rememberUpdatedState(onRemove)

    // SwipeActionBackground draws the actions, because the library cannot draw them behind the row's corners.
    val startSwipe =
        remember(startAction, haptics) {
            SwipeAction(
                onSwipe = {
                    currentOnAction(startAction)
                    haptics.perform(HapticEvent.CONFIRM)
                },
                icon = {},
                background = Color.Transparent,
            )
        }
    val endSwipe =
        remember(endAction, haptics) {
            SwipeAction(
                onSwipe = {
                    currentOnRemove?.invoke() ?: currentOnAction(endAction)
                    haptics.perform(HapticEvent.CONFIRM)
                },
                icon = {},
                background = Color.Transparent,
            )
        }

    val swipeState = rememberSwipeableActionsState()
    val thresholdPx = with(LocalDensity.current) { threshold.toPx() }
    val direction by remember(swipeState) { derivedStateOf { sign(swipeState.offset.value) } }
    val isThresholdReached by remember(swipeState, thresholdPx) {
        derivedStateOf { swipeState.isResettingOnRelease || abs(swipeState.offset.value) > thresholdPx }
    }
    // The offset is absolute, so a positive one uncovers the end action in right-to-left layouts.
    val isStartAction = (direction > 0f) == (LocalLayoutDirection.current == LayoutDirection.Ltr)
    val shown =
        when {
            direction == 0f -> null
            isStartAction -> start
            else -> end
        }
    val colorScheme = MaterialTheme.colorScheme

    Box(modifier.clip(LocalSwipeRowShape.current)) {
        if (shown != null) {
            SwipeActionBackground(
                icon = shown.icon,
                contentDescription = shown.label,
                alignment = if (isStartAction) Alignment.CenterStart else Alignment.CenterEnd,
                isThresholdReached = isThresholdReached,
                // The current song's row is primaryContainer, so no action uses that color.
                containerColor = if (shown.remove) colorScheme.errorContainer else colorScheme.secondaryContainer,
                contentColor = if (shown.remove) colorScheme.onErrorContainer else colorScheme.onSecondaryContainer,
                modifier = Modifier.matchParentSize(),
            )
        }
        CompositionLocalProvider(LocalHapticFeedback provides thresholdHaptics) {
            SwipeableActionsBox(
                state = swipeState,
                swipeThreshold = threshold,
                backgroundUntilSwipeThreshold = Color.Transparent,
                startActions = if (start != null) listOf(startSwipe) else emptyList(),
                endActions = if (end != null) listOf(endSwipe) else emptyList(),
            ) {
                CompositionLocalProvider(
                    LocalHapticFeedback provides inheritedFeedback,
                    LocalSwipeRowColor provides if (shown != null) colorScheme.surfaceContainer else Color.Transparent,
                ) { content() }
            }
        }
    }
}
