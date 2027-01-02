package com.megaplayer.shared.auth

import com.megaplayer.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class YouTubeSyncRetriesTest {
    private val network = MutableStateFlow(PlaybackNetworkStateStore.current.copy(connected = true))
    private var calls = 0

    private fun TestScope.retries() = YouTubeSyncRetries(backgroundScope, network, listOf(1.seconds, 2.seconds))

    private fun YouTubeSyncRetries.report(
        byUser: Boolean = false,
        works: () -> Boolean = { false },
    ) {
        lateinit var failure: YouTubeSyncState.Failure
        failure =
            YouTubeSyncState.Failure("likes") {
                calls++
                if (works()) succeeded("likes") else failed(failure, replaceExisting = false, byUser = false, retried = false)
            }
        failed(failure, replaceExisting = false, byUser = byUser, retried = false)
    }

    @Test
    fun backgroundFailureIsShownOnlyAfterEveryRetry() =
        runTest {
            val retries = retries()
            retries.report()
            assertTrue("likes" in retries.failures.value)
            assertTrue(retries.visible.value.isEmpty())
            wait(1)
            assertEquals(1, calls)
            assertTrue(retries.visible.value.isEmpty())
            wait(2)
            assertEquals(2, calls)
            assertEquals(setOf("likes"), retries.visible.value.keys)
        }

    @Test
    fun retryThatHelpsIsNeverShown() =
        runTest {
            val retries = retries()
            retries.report { true }
            wait(10)
            assertEquals(1, calls)
            assertTrue(retries.failures.value.isEmpty())
            assertTrue(retries.visible.value.isEmpty())
        }

    @Test
    fun whatAPersonAskedForIsShownAtOnce() =
        runTest {
            val retries = retries()
            retries.report(byUser = true)
            assertEquals(setOf("likes"), retries.visible.value.keys)
        }

    @Test
    fun retriesWaitForTheConnection() =
        runTest {
            val retries = retries()
            network.value = network.value.copy(connected = false)
            retries.report(byUser = true) { true }
            wait(60)
            assertEquals(0, calls)
            assertTrue(retries.visible.value.isEmpty())
            network.value = network.value.copy(connected = true)
            runCurrent()
            assertEquals(1, calls)
            assertTrue(retries.failures.value.isEmpty())
        }

    @Test
    fun dismissedFailureStaysQuietUntilAPersonAsks() =
        runTest {
            val retries = retries()
            retries.report()
            wait(3)
            retries.dismiss(retries.visible.value.values)
            retries.report()
            wait(60)
            assertTrue(retries.visible.value.isEmpty())
            retries.report(byUser = true)
            assertFalse(retries.visible.value.isEmpty())
        }

    @Test
    fun operationsAreNamedByWhatPeopleKnow() {
        assertEquals(YouTubeSyncPart.LIKES, youTubeSyncPart("votes"))
        assertEquals(YouTubeSyncPart.PLAYLISTS, youTubeSyncPart("playlist-membership"))
        assertEquals(YouTubeSyncPart.LIBRARY, youTubeSyncPart("song-library:abc"))
    }

    private fun TestScope.wait(seconds: Int) {
        advanceTimeBy(seconds.seconds)
        runCurrent()
    }
}
