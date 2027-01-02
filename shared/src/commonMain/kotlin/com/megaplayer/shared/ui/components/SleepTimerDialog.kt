/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.close
import com.megaplayer.shared.generated.resources.minutes
import com.megaplayer.shared.generated.resources.sleep_timer
import com.megaplayer.shared.generated.resources.sleep_timer_cancel
import com.megaplayer.shared.generated.resources.sleep_timer_end_current_song
import com.megaplayer.shared.generated.resources.sleep_timer_end_of_playlist
import com.megaplayer.shared.generated.resources.sleep_timer_end_of_song
import com.megaplayer.shared.generated.resources.sleep_timer_fade
import com.megaplayer.shared.generated.resources.sleep_timer_fade_description
import com.megaplayer.shared.generated.resources.sleep_timer_fade_out_enabled
import com.megaplayer.shared.generated.resources.sleep_timer_finish_song
import com.megaplayer.shared.generated.resources.sleep_timer_hour
import com.megaplayer.shared.generated.resources.sleep_timer_minute
import com.megaplayer.shared.generated.resources.sleep_timer_remaining
import com.megaplayer.shared.generated.resources.start
import com.megaplayer.shared.generated.resources.tempo_pitch_decrease
import com.megaplayer.shared.generated.resources.tempo_pitch_increase
import com.megaplayer.shared.playback.SleepTimerState
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.utils.formatDuration
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val MILLIS_PER_MINUTE = 60_000L
private const val MINUTES_PER_TURN = 60
private const val MAX_TIMER_MINUTES = 23 * 60 + 59

// The answers that are not a number of minutes, next to the minutes in one row of chips.
private const val END_OF_SONG = -1
private const val END_OF_PLAYLIST = -2

@Composable
fun SleepTimerDialog(
    state: SleepTimerState,
    onDismiss: () -> Unit,
    onStart: (durationMs: Long, fadeOut: Boolean, finishCurrentSong: Boolean) -> Unit,
    onStopAfterCurrentSong: (fadeOut: Boolean) -> Unit,
    onStopAtEndOfPlaylist: (fadeOut: Boolean) -> Unit,
    onCancelTimer: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val popupSession = LocalPopupSession.current
    var displayedState by remember { mutableStateOf(state) }
    if (popupSession == null || popupSession.state.targetVisible) {
        displayedState = state
    }
    val defaults = remember { Settings.shared.sleepTimerDefaults }
    var minutes by rememberSaveable { mutableIntStateOf(defaults.durationMinutes) }
    var choice by rememberSaveable { mutableIntStateOf(defaults.durationMinutes) }
    var finishCurrentSong by rememberSaveable { mutableStateOf(defaults.finishCurrentSong) }
    var fadeOut by rememberSaveable { mutableStateOf(defaults.fadeOut) }
    val fadeOutSelected = fadeOut && state.isFadeOutAvailable
    val quickStop = choice == END_OF_SONG || choice == END_OF_PLAYLIST

    fun setMinutes(value: Int) {
        minutes = value
        choice = value
    }

    TileSheet(onDismiss, stringResource(Res.string.sleep_timer), MegaPlayerIcons.Outlined.Bedtime, onBack = onBack) {
        if (displayedState.isActive) {
            ActiveTimerSummary(displayedState, state.isFadeOutAvailable)
            SheetButtons(
                confirmText = stringResource(Res.string.sleep_timer_cancel),
                onConfirm = {
                    onCancelTimer()
                    onDismiss()
                },
                dismissText = stringResource(Res.string.close),
                onDismiss = onDismiss,
            )
            return@TileSheet
        }
        TimerDial(minutes, active = !quickStop, onChange = ::setMinutes)
        SheetChips(
            options =
                listOf(15, 30, 45, 60).map { it to pluralStringResource(Res.plurals.minutes, it, it) } +
                    listOf(
                        END_OF_SONG to stringResource(Res.string.sleep_timer_end_of_song),
                        END_OF_PLAYLIST to stringResource(Res.string.sleep_timer_end_of_playlist),
                    ),
            selected = choice,
        ) { if (it > 0) setMinutes(it) else choice = it }
        TileGrid(
            listOf(
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.MusicNote,
                    title = stringResource(Res.string.sleep_timer_finish_song),
                    enabled = !quickStop,
                    selected = finishCurrentSong,
                    onClick = { finishCurrentSong = !finishCurrentSong },
                ),
                PlayerMenuAction(
                    icon = MegaPlayerIcons.AutoMirrored.Outlined.VolumeDown,
                    title = stringResource(Res.string.sleep_timer_fade),
                    description = stringResource(Res.string.sleep_timer_fade_description),
                    enabled = state.isFadeOutAvailable,
                    selected = fadeOutSelected,
                    onClick = { fadeOut = !fadeOut },
                ),
            ),
        )
        SheetButtons(
            confirmText = stringResource(Res.string.start),
            confirmIcon = MegaPlayerIcons.Filled.PlayArrow,
            onConfirm = {
                when (choice) {
                    END_OF_SONG -> onStopAfterCurrentSong(fadeOutSelected)
                    END_OF_PLAYLIST -> onStopAtEndOfPlaylist(fadeOutSelected)
                    else -> onStart(minutes * MILLIS_PER_MINUTE, fadeOutSelected, finishCurrentSong)
                }
                onDismiss()
            },
            dismissText = stringResource(Res.string.cancel),
            onDismiss = onDismiss,
        )
    }
}

/** One step of the dial: exact for short timers, coarse for long ones, always to a round number. */
internal fun stepTimerMinutes(
    minutes: Int,
    forward: Boolean,
): Int {
    val from = if (forward) minutes else minutes - 1
    val step =
        when {
            from < 10 -> 1
            from < 60 -> 5
            else -> 15
        }
    val stepped = if (forward) (minutes / step + 1) * step else from / step * step
    return stepped.coerceIn(1, MAX_TIMER_MINUTES)
}

@Composable
private fun TimerDial(
    minutes: Int,
    active: Boolean,
    onChange: (Int) -> Unit,
) {
    val alpha by animateFloatAsState(if (active) 1f else 0.38f, MaterialTheme.motionScheme.fastEffectsSpec())
    val turn by animateFloatAsState(
        (minutes.toFloat() / MINUTES_PER_TURN).coerceAtMost(1f),
        MaterialTheme.motionScheme.defaultSpatialSpec(),
    )
    val label = stringResource(Res.string.sleep_timer_minute)
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DialButton(MegaPlayerIcons.Filled.Remove, stringResource(Res.string.tempo_pitch_decrease, label), minutes > 1) {
            onChange(stepTimerMinutes(minutes, forward = false))
        }
        Box(Modifier.graphicsLayer { this.alpha = alpha }, contentAlignment = Alignment.Center) {
            WavyCircularProgressIndicator(progress = { turn.coerceIn(0f, 1f) }, modifier = Modifier.size(156.dp), animate = active)
            // The value shrinks at a large font, so it stays inside the ring and leaves room for the buttons.
            Column(Modifier.widthIn(max = 124.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (minutes < MINUTES_PER_TURN) {
                        minutes.toString()
                    } else {
                        "${minutes / MINUTES_PER_TURN}:${(minutes % MINUTES_PER_TURN).toString().padStart(2, '0')}"
                    },
                    style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    autoSize = TextAutoSize.StepBased(maxFontSize = MaterialTheme.typography.displayMedium.fontSize),
                    maxLines = 1,
                )
                Text(
                    if (minutes < MINUTES_PER_TURN) label else stringResource(Res.string.sleep_timer_hour),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DialButton(MegaPlayerIcons.Filled.Add, stringResource(Res.string.tempo_pitch_increase, label), minutes < MAX_TIMER_MINUTES) {
            onChange(stepTimerMinutes(minutes, forward = true))
        }
    }
}

@Composable
private fun DialButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(onClick, IconButtonDefaults.shapes(), Modifier.size(56.dp), enabled = enabled) {
        Icon(icon, contentDescription = description)
    }
}

@Composable
private fun ActiveTimerSummary(
    state: SleepTimerState,
    isFadeOutAvailable: Boolean,
) {
    SheetCard {
        Text(
            when {
                state.stopAtEndOfPlaylist && !state.stopAfterCurrentSong -> stringResource(Res.string.sleep_timer_end_of_playlist)
                state.stopAfterCurrentSong && !state.stopAtEndOfPlaylist -> stringResource(Res.string.sleep_timer_end_current_song)
                else -> stringResource(Res.string.sleep_timer_remaining, formatSleepTimerRemaining(state.remainingMs))
            },
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
        )
        if (state.finishCurrentSong) Text(stringResource(Res.string.sleep_timer_finish_song), Modifier.padding(top = 6.dp))
        if (state.fadeOut && isFadeOutAvailable) {
            Text(stringResource(Res.string.sleep_timer_fade_out_enabled), Modifier.padding(top = 6.dp))
        }
    }
}

fun formatSleepTimerRemaining(remainingMs: Long?): String = remainingMs?.let { formatDuration(it, hideLeadingZeroUnits = true) } ?: "--:--"
