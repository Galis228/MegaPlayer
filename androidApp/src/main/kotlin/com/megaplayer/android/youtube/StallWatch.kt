package com.megaplayer.android.youtube

/**
 * Notices a video that loads but gets no data, and says what to do about it: ask for fresh addresses a few times, then
 * give up. Without it a connection that died while the app was asleep keeps the video loading for minutes.
 */
internal class StallWatch(
    private val limitMs: Long = 15_000,
    /** Finding the streams tries several ways and has a time limit of its own. */
    private val openingLimitMs: Long = 60_000,
    private val maxRefreshes: Int = 2,
) {
    enum class Step { WAIT, REFRESH, GIVE_UP }

    /** Attempts since the video last played well. */
    var refreshes = 0
        private set
    private var checkedAt: Long? = null
    private var stalledMs = 0L
    private var playedMs = 0L
    private var furthest = emptyList<Long>()

    /** The wait begins anew: loading has just started, or somebody has moved to another place. */
    fun restart() {
        checkedAt = null
        stalledMs = 0L
        furthest = emptyList()
    }

    /** Another video has all its attempts again. */
    fun reset() {
        restart()
        refreshes = 0
        playedMs = 0L
    }

    /** Called while the video plays, [ms] after the last time. */
    fun played(ms: Long) {
        playedMs += ms
        if (playedMs >= PLAYED_WELL_MS) refreshes = 0
    }

    /**
     * Called a few times a second while the video loads. [arrived] is how far each stream has got, in any unit, or null
     * while the streams are still looked up.
     */
    fun check(
        nowMs: Long,
        arrived: List<Long>?,
        connected: Boolean,
    ): Step {
        // A long gap means that the system froze the app, and nothing could arrive meanwhile.
        val passed = checkedAt?.let { (nowMs - it).coerceIn(0L, MAX_GAP_MS) } ?: 0L
        checkedAt = nowMs
        playedMs = 0L
        val now = arrived.orEmpty()
        // A stream that is opened again starts from the beginning, which is not progress.
        val progress = now.size != furthest.size || now.zip(furthest).any { (new, old) -> new > old }
        furthest = if (now.size != furthest.size) now else now.zip(furthest) { new, old -> maxOf(new, old) }
        if (progress || !connected) {
            stalledMs = 0L
            return Step.WAIT
        }
        stalledMs += passed
        if (stalledMs < if (arrived == null) openingLimitMs else limitMs) return Step.WAIT
        restart()
        if (refreshes < maxRefreshes) {
            refreshes++
            return Step.REFRESH
        }
        refreshes = 0
        return Step.GIVE_UP
    }

    private companion object {
        const val MAX_GAP_MS = 2_000L
        const val PLAYED_WELL_MS = 10_000L
    }
}

/** After this long the server has forgotten a paused video. */
private const val LONG_PAUSE_MS = 30 * 60_000L

/** Whether a paused video needs new addresses to go on: they expire and belong to the network they were asked from. */
internal fun streamsAreStale(
    nowMs: Long,
    expiresAtMs: Long?,
    openedOn: String,
    network: String,
    connected: Boolean,
    pausedMs: Long,
): Boolean {
    // Without internet there is nothing to replace them with, and a part of the video is still loaded.
    if (!connected) return false
    return (expiresAtMs != null && nowMs >= expiresAtMs) || (openedOn.isNotEmpty() && openedOn != network) || pausedMs >= LONG_PAUSE_MS
}
