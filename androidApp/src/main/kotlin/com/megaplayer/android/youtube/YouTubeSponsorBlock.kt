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
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockClient
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockPart
import com.megaplayer.shared.playback.sponsorblock.chosenSponsorBlockCategories
import com.megaplayer.shared.playback.sponsorblock.toSkip
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockAction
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

    private val wanted = HashSet<Skip>()

    /** The part being left. Skipping it again before it is over would hold the video in place. */
    private var leaving: Skip? = null

    /** The last answer of [toSkip]; it is asked for twice a second. */
    private class Chosen(
        val parts: List<SponsorBlockPart>,
        val categories: String,
        val ranges: List<LongRange>,
    )

    private var chosen: Chosen? = null

    fun load(
        videoId: String,
        scope: CoroutineScope,
    ) {
        // Nothing found may also mean no connection; the client itself remembers the answers of the server.
        if (!Settings.shared.youtubeSponsorBlock || !parts[videoId].isNullOrEmpty()) return
        scope.launch {
            val found = SponsorBlockClient.shared.videoParts(videoId)
            if (parts.size > 50) parts.clear()
            parts[videoId] = found
        }
    }

    /** Called a few times a second while [videoId] plays. */
    @UnstableApi
    fun skip(
        player: ExoPlayer,
        videoId: String,
    ) {
        val action = Settings.shared.sponsorBlockAction
        if (!Settings.shared.youtubeSponsorBlock || action == SponsorBlockAction.MARK) {
            offered = null
            return
        }
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return
        val position = player.currentPosition
        val skip = segmentAt(toSkip(videoId), position, duration)?.let { Skip(videoId, it) }
        if (action == SponsorBlockAction.BUTTON) {
            offered = skip
            return
        }
        offered = null
        if (skip == leaving) return
        leaving = skip
        if (skip == null || skip in wanted) return
        leave(player, skip, duration)
        if (Settings.shared.sponsorBlockUndoSeconds > 0) lastSkip = skip
    }

    /** Skips the offered part. */
    @UnstableApi
    fun skipOffered(player: ExoPlayer) {
        val skip = offered ?: return
        offered = null
        leave(player, skip, player.duration.takeIf { it != C.TIME_UNSET } ?: return)
    }

    @UnstableApi
    private fun leave(
        player: ExoPlayer,
        skip: Skip,
        duration: Long,
    ) {
        // The nearest key frame, enough for a finger on the bar, may lie before the end of the part.
        val usual = player.seekParameters
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo(skip.segment.last.coerceAtMost(duration))
        player.setSeekParameters(usual)
    }

    private fun toSkip(videoId: String): List<LongRange> {
        val all = parts[videoId] ?: return emptyList()
        val categories = Settings.shared.sponsorBlockCategories
        chosen?.takeIf { it.parts === all && it.categories == categories }?.let { return it.ranges }
        return all.toSkip(chosenSponsorBlockCategories(categories)).also { chosen = Chosen(all, categories, it) }
    }

    /** Goes back to the skipped part and leaves it alone from now on. */
    fun undo(player: Player) {
        val skip = lastSkip ?: return
        wanted += skip
        lastSkip = null
        player.seekTo(skip.segment.first)
    }

    fun forgetSkip() {
        lastSkip = null
        offered = null
    }

    /** The marked part at [position]. One reaching past the end belongs to another cut of the video. */
    internal fun segmentAt(
        segments: List<LongRange>,
        position: Long,
        duration: Long,
    ): LongRange? = segments.firstOrNull { position >= it.first && position < it.last - 500 && it.last <= duration + 1_000 }
}
