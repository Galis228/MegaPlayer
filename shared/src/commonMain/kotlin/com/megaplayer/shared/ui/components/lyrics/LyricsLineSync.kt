/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.shared.ui.components.lyrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import com.megaplayer.shared.api.lyrics.LyricsUtils.lyricsPositionForOffset
import com.megaplayer.shared.model.LyricsEntry
import com.megaplayer.shared.ui.components.lyrics.words.LyricsAnimationStyle
import kotlinx.coroutines.flow.StateFlow

internal class LyricsViewPosition(
    val position: State<Long>,
    val deadlinePosition: State<LyricsDeadlinePosition>?,
)

internal fun isWordByWordLyrics(
    lyrics: List<LyricsEntry>,
    isLrcSynced: Boolean,
    animationStyle: LyricsAnimationStyle,
    romanizationActive: Boolean,
): Boolean =
    isLrcSynced &&
        animationStyle != LyricsAnimationStyle.NONE &&
        lyrics.any { it.hasAnimatedWordTiming(romanizationActive) }

/** The lyrics view clock: frame-smooth for word timing, deadline-driven for line timing. */
@Composable
internal fun rememberLyricsViewPosition(
    lyrics: List<LyricsEntry>,
    timelineItems: List<LyricsTimelineItem>,
    isWordByWord: Boolean,
    positionFlow: StateFlow<Long>,
    positionReader: (() -> Long)?,
    playbackSpeed: Float,
    isPlaying: Boolean,
    songKey: String?,
    effectiveOffsetMs: Int,
    isCasting: Boolean,
    isBuffering: Boolean,
    enabled: Boolean,
): LyricsViewPosition {
    val deadlines =
        remember(timelineItems, lyrics, isWordByWord) {
            if (isWordByWord) emptyList() else buildLineLyricsDeadlines(timelineItems, lyrics)
        }
    val deadlinePosition =
        if (!isWordByWord) {
            rememberDeadlineLyricsPositionState(
                positionFlow = positionFlow,
                deadlines = deadlines,
                playbackSpeed = playbackSpeed,
                positionReader = positionReader,
                isPlaying = isPlaying,
                songId = songKey,
                timingOffsetMs = effectiveOffsetMs,
                isCasting = isCasting,
                enabled = enabled,
                isBuffering = isBuffering,
            )
        } else {
            null
        }
    val position =
        if (deadlinePosition != null) {
            remember(deadlinePosition, effectiveOffsetMs) {
                derivedStateOf { lyricsPositionForOffset(deadlinePosition.value.positionMs, effectiveOffsetMs) }
            }
        } else {
            val smoothPosition =
                rememberSmoothLyricsPositionState(
                    positionFlow = positionFlow,
                    playbackSpeed = playbackSpeed,
                    positionReader = positionReader,
                    isPlaying = isPlaying,
                    songId = songKey,
                    isCasting = isCasting,
                    isBuffering = isBuffering,
                    enabled = enabled,
                )
            remember(smoothPosition, effectiveOffsetMs) {
                derivedStateOf { lyricsPositionForOffset(smoothPosition.longValue, effectiveOffsetMs) }
            }
        }
    return remember(position, deadlinePosition) { LyricsViewPosition(position, deadlinePosition) }
}
