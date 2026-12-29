package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.megaplayer.shared.playback.sponsorblock.SponsorBlockClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Skips the advertising inside YouTube videos that viewers of SponsorBlock have marked. */
object YouTubeSponsorBlock {
    private const val PREFS = "youtube_settings"
    private const val ENABLED = "sponsor_block"

    data class Skip(
        val videoId: String,
        val segment: LongRange,
    )

    val segments = mutableStateMapOf<String, List<LongRange>>()

    /** The last skipped part, offered to be watched after all for a few seconds. */
    var lastSkip by mutableStateOf<Skip?>(null)
        private set

    private val wanted = HashSet<Skip>()

    /** The part being left. Skipping it again before it is over would hold the video in place. */
    private var leaving: Skip? = null
    private var enabledState by mutableStateOf<Boolean?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun enabled(context: Context): Boolean = enabledState ?: prefs(context).getBoolean(ENABLED, true).also { enabledState = it }

    fun setEnabled(
        context: Context,
        enabled: Boolean,
    ) {
        enabledState = enabled
        prefs(context).edit { putBoolean(ENABLED, enabled) }
    }

    fun load(
        context: Context,
        videoId: String,
        scope: CoroutineScope,
    ) {
        // Nothing found may also mean no connection; the client itself remembers the answers of the server.
        if (!enabled(context) || !segments[videoId].isNullOrEmpty()) return
        scope.launch {
            val found = SponsorBlockClient.shared.videoSegments(videoId)
            if (segments.size > 50) segments.clear()
            segments[videoId] = found
        }
    }

    /** Called a few times a second while [videoId] plays. */
    @UnstableApi
    fun skip(
        context: Context,
        player: ExoPlayer,
        videoId: String,
    ) {
        if (!enabled(context)) return
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return
        val position = player.currentPosition
        val skip = segmentAt(segments[videoId].orEmpty(), position, duration)?.let { Skip(videoId, it) }
        if (skip == leaving) return
        leaving = skip
        if (skip == null || skip in wanted) return
        // The nearest key frame, enough for a finger on the bar, may lie before the end of the part.
        val usual = player.seekParameters
        player.setSeekParameters(SeekParameters.EXACT)
        player.seekTo(skip.segment.last.coerceAtMost(duration))
        player.setSeekParameters(usual)
        lastSkip = skip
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
    }

    /** The marked part at [position]. One reaching past the end belongs to another cut of the video. */
    internal fun segmentAt(
        segments: List<LongRange>,
        position: Long,
        duration: Long,
    ): LongRange? = segments.firstOrNull { position >= it.first && position < it.last - 500 && it.last <= duration + 1_000 }
}
