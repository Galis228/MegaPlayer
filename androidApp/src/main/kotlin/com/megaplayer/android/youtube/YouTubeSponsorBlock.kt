package com.megaplayer.android.youtube

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.media3.common.C
import androidx.media3.common.Player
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
        if (!enabled(context) || videoId in segments) return
        scope.launch {
            val found = SponsorBlockClient.shared.videoSegments(videoId)
            if (segments.size > 50) segments.clear()
            segments[videoId] = found
        }
    }

    /** Called a few times a second while [videoId] plays. */
    fun skip(
        context: Context,
        player: Player,
        videoId: String,
    ) {
        if (!enabled(context)) return
        val duration = player.duration.takeIf { it != C.TIME_UNSET } ?: return
        val position = player.currentPosition
        val segment =
            segmentAt(segments[videoId].orEmpty(), position, duration)
                ?.takeIf { Skip(videoId, it) !in wanted } ?: return
        player.seekTo(segment.last)
        lastSkip = Skip(videoId, segment)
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
