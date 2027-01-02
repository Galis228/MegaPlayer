package com.megaplayer.android.youtube

import com.megaplayer.android.youtube.StallWatch.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StallWatchTest {
    private val watch = StallWatch(limitMs = 15_000, openingLimitMs = 60_000, maxRefreshes = 2)
    private var now = 0L

    /** The first step other than waiting within [ms], and when it came. */
    private fun load(
        ms: Long,
        connected: Boolean = true,
        arrived: (Long) -> List<Long>?,
    ): Pair<Step, Long> {
        val start = now
        while (now - start < ms) {
            now += 500
            val step = watch.check(now, arrived(now), connected)
            if (step != Step.WAIT) return step to now - start
        }
        return Step.WAIT to ms
    }

    @Test
    fun streamWithoutDataIsRefreshedTwiceAndThenGivenUp() {
        val steps = List(3) { load(60_000) { listOf(100L, 200L) } }

        assertEquals(listOf(Step.REFRESH, Step.REFRESH, Step.GIVE_UP), steps.map { it.first })
        assertTrue(steps.all { it.second in 15_000..16_000 })
        // "Try again" has all the attempts again.
        assertEquals(Step.REFRESH, load(60_000) { listOf(100L) }.first)
    }

    @Test
    fun slowStreamIsLeftAlone() {
        assertEquals(Step.WAIT, load(300_000) { listOf(100L, it / 10_000) }.first)
    }

    @Test
    fun streamOpenedAgainAndAgainIsNotProgress() {
        assertEquals(Step.REFRESH, load(60_000) { listOf(if (it % 2_000 == 0L) 0L else 500L) }.first)
    }

    @Test
    fun nothingIsAskedForWithoutInternet() {
        assertEquals(Step.WAIT, load(300_000, connected = false) { listOf(100L) }.first)
        // The connection is back, and the stream has its time anew.
        assertEquals(Step.WAIT, load(14_000) { listOf(100L) }.first)
    }

    @Test
    fun lookingForStreamsMayTakeLonger() {
        val (step, after) = load(120_000) { null }
        assertEquals(Step.REFRESH, step)
        assertTrue(after >= 60_000)
    }

    @Test
    fun timeAsleepDoesNotCount() {
        load(1_000) { listOf(100L) }
        now += 3_600_000
        assertEquals(Step.WAIT, load(10_000) { listOf(100L) }.first)
    }

    @Test
    fun attemptsComeBackAfterPlayingWell() {
        repeat(2) { load(60_000) { listOf(100L) } }
        repeat(20) { watch.played(500) }
        watch.restart()
        assertEquals(Step.REFRESH, load(60_000) { listOf(100L) }.first)
    }

    @Test
    fun shortMomentOfPlayingDoesNotBringAttemptsBack() {
        repeat(2) { load(60_000) { listOf(100L) } }
        repeat(4) { watch.played(500) }
        watch.restart()
        assertEquals(Step.GIVE_UP, load(60_000) { listOf(100L) }.first)
    }

    @Test
    fun pausedVideoNeedsNewAddressesWhenTheOldOnesAreNoLongerGood() {
        fun stale(
            expiresAt: Long? = 1_000,
            openedOn: String = "wifi",
            connected: Boolean = true,
            paused: Long = 0,
        ) = streamsAreStale(500, expiresAt, openedOn, "wifi", connected, paused)

        assertFalse(stale())
        assertFalse(stale(expiresAt = null, paused = 60_000))
        assertTrue(stale(expiresAt = 500))
        assertTrue(stale(openedOn = "mobile"))
        assertTrue(stale(paused = 3_600_000))
        // Opened before Android told which network it is.
        assertFalse(stale(openedOn = ""))
        assertFalse(stale(expiresAt = 500, connected = false))
    }
}
