package com.megaplayer.android.youtube

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.megaplayer.shared.playback.sponsorblock.SPONSOR_BLOCK_HIGHLIGHT
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockClient
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockPart
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockStretch
import com.megaplayer.shared.playback.sponsorblock.lengthWithout
import com.megaplayer.shared.playback.sponsorblock.sponsorBlockBehaviors
import com.megaplayer.shared.playback.sponsorblock.toLeave
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Skips the parts of YouTube videos that viewers of SponsorBlock have marked and the user does not want to see. */
object YouTubeSponsorBlock {
    data class Skip(
        val videoId: String,
        val segment: LongRange,
    )

    /** What is marked in the last videos, of every category. */
    val parts = mutableStateMapOf<String, List<SponsorBlockPart>>()

    /** The last skipped part, offered to be watched after all for a few seconds. */
    var lastSkip by mutableStateOf<Skip?>(null)
        private set

    /** The part that plays right now, offered to be skipped when that is not done by itself. */
    var offered by mutableStateOf<Skip?>(null)
        private set

    /** The main moment of the video while it is still ahead, offered to be gone to. */
    var highlight by mutableStateOf<Skip?>(null)
        private set

    /** Parts the user went back to. */
    private val wanted = HashSet<Skip>()

    /** Parts skipped once in this playback; after that a button is offered. */
    private val left = HashSet<Skip>()

    /** The part being left. Skipping it again before it is over would hold the video in place. */
    private var leaving: Skip? = null

    /** What the last skip added to the saved time, to be taken away when it is undone. */
    private var lastSavedMs = 0L

    /** Set while the user looks at how an own mark would be skipped: the marks of others would interfere. */
    var paused = false

    /** The last answer of [toLeave]; it is asked for twice a second. */
    private class Chosen(
        val parts: List<SponsorBlockPart>,
        val actions: String,
        val shortest: Int,
        val stretches: List<SponsorBlockStretch>,
    )

    private var chosen: Chosen? = null

    fun load(
        videoId: String,
        scope: CoroutineScope,
    ) {
        // A new playback skips once more.
        left.removeAll { it.videoId == videoId }
        // Nothing found may also mean no connection; the client itself remembers the answers of the server.
        if (!Settings.shared.youtubeSponsorBlock || !parts[videoId].isNullOrEmpty()) return
        scope.launch {
            val found = SponsorBlockClient.shared.videoParts(videoId)
            if (parts.size > 50) parts.clear()
            parts[videoId] = found
        }
    }

    /** Asks the server again after something was sent there. */
    suspend fun reload(videoId: String) {
        SponsorBlockClient.shared.forget(videoId)
        val found = SponsorBlockClient.shared.videoParts(videoId)
        // Nothing may also mean no connection.
        if (found.isNotEmpty()) parts[videoId] = found
    }

    /** Called a few times a second while [videoId] plays. */
    @UnstableApi
    fun skip(
        player: ExoPlayer,
        videoId: String,
    ) {
        val settings = Settings.shared
        if (!settings.youtubeSponsorBlock || paused) {
            offered = null
            highlight = null
            return
        }
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return
        val position = player.currentPosition
        highlight = highlightAfter(videoId, position, duration)
        val stretch = stretchAt(toLeave(videoId), position, duration)
        val skip = stretch?.let { Skip(videoId, it.range) }
        if (skip == null || skip != leaving) leaving = null
        offered = null
        if (stretch == null || skip == null || skip == leaving || skip in wanted) return
        if (stretch.behavior == SponsorBlockBehavior.BUTTON || skip in left) {
            offered = skip
            return
        }
        if (stretch.behavior == SponsorBlockBehavior.ONCE) left += skip
        leave(player, skip, duration)
        if (settings.sponsorBlockUndoSeconds > 0) lastSkip = skip
    }

    /** Skips the offered part. */
    @UnstableApi
    fun skipOffered(player: ExoPlayer) {
        val skip = offered ?: return
        offered = null
        leave(player, skip, player.duration.takeIf { it != C.TIME_UNSET } ?: return)
    }

    /** Goes to the main moment. */
    @UnstableApi
    fun goToHighlight(player: ExoPlayer) {
        val moment = highlight ?: return
        highlight = null
        seekExactly(player, moment.segment.first)
    }

    @UnstableApi
    private fun leave(
        player: ExoPlayer,
        skip: Skip,
        duration: Long,
    ) {
        leaving = skip
        val target = skip.segment.last.coerceAtMost(duration)
        lastSavedMs = (target - player.currentPosition).coerceAtLeast(0)
        val settings = Settings.shared
        settings.sponsorBlockSkippedCount++
        settings.sponsorBlockSavedMs += lastSavedMs
        seekExactly(player, target)
    }

    @UnstableApi
    internal fun seekExactly(
        player: ExoPlayer,
        position: Long,
    ) {
        // The nearest key frame, enough for a finger on the bar, may lie before the end of the part.
        val usual = player.seekParameters
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo(position)
        player.setSeekParameters(usual)
    }

    private fun toLeave(videoId: String): List<SponsorBlockStretch> {
        val all = parts[videoId] ?: return emptyList()
        val actions = Settings.shared.sponsorBlockActions
        val shortest = Settings.shared.sponsorBlockShortestSeconds
        chosen?.takeIf { it.parts === all && it.actions == actions && it.shortest == shortest }?.let { return it.stretches }
        return all
            .toLeave(sponsorBlockBehaviors(actions), shortest * 1_000L)
            .also { chosen = Chosen(all, actions, shortest, it) }
    }

    private fun highlightAfter(
        videoId: String,
        position: Long,
        duration: Long,
    ): Skip? {
        val moment = parts[videoId]?.firstOrNull { it.category == SPONSOR_BLOCK_HIGHLIGHT }?.range ?: return null
        if (sponsorBlockBehaviors()[SPONSOR_BLOCK_HIGHLIGHT] != SponsorBlockBehavior.BUTTON) return null
        return Skip(videoId, moment).takeIf { position < moment.first - 2_000 && moment.first < duration }
    }

    /** How long [videoId] is without the parts that are skipped, or null when nothing is. */
    fun realLength(
        videoId: String,
        duration: Long,
    ): Long? {
        if (!Settings.shared.youtubeSponsorBlock || duration <= 0) return null
        return toLeave(videoId).lengthWithout(duration).takeIf { it < duration }
    }

    /** Goes back to the skipped part and leaves it alone from now on. */
    fun undo(player: Player) {
        val skip = lastSkip ?: return
        wanted += skip
        lastSkip = null
        val settings = Settings.shared
        settings.sponsorBlockSkippedCount = (settings.sponsorBlockSkippedCount - 1).coerceAtLeast(0)
        settings.sponsorBlockSavedMs = (settings.sponsorBlockSavedMs - lastSavedMs).coerceAtLeast(0)
        player.seekTo(skip.segment.first)
    }

    /** The message about the last skip has been shown long enough. */
    fun forgetUndo() {
        lastSkip = null
    }

    fun forgetSkip() {
        lastSkip = null
        offered = null
        highlight = null
    }

    /** The marked part at [position]. One reaching past the end belongs to another cut of the video. */
    internal fun stretchAt(
        stretches: List<SponsorBlockStretch>,
        position: Long,
        duration: Long,
    ): SponsorBlockStretch? =
        stretches.firstOrNull { (range) -> position >= range.first && position < range.last - 500 && range.last <= duration + 1_000 }
}
