package com.megaplayer.shared.playback.sponsorblock

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

class SponsorBlockTest {
    @Test
    fun keepsWhatWasChosenAndMergesWhatTouches() {
        val parts =
            listOf(
                SponsorBlockPart(0L..5_000L, "intro"),
                SponsorBlockPart(4_000L..9_000L, "sponsor"),
                SponsorBlockPart(20_000L..30_000L, "selfpromo"),
                SponsorBlockPart(22_000L..25_000L, "sponsor"),
            )
        assertEquals(listOf(4_000L..9_000L, 20_000L..30_000L), parts.toSkip(setOf("sponsor", "selfpromo")))
        assertEquals(listOf(0L..9_000L, 22_000L..25_000L), parts.toSkip(setOf("sponsor", "intro")))
        assertEquals(emptyList(), parts.toSkip(emptySet()))
    }

    @Test
    fun ignoresUnknownCategories() {
        assertEquals(setOf("sponsor", "filler"), chosenSponsorBlockCategories("sponsor,old,filler"))
        assertEquals(emptySet(), chosenSponsorBlockCategories(""))
    }

    @Test
    fun asksAgainSoonAfterAFailureButRemembersThatNothingWasFound() =
        runTest {
            val time = TestTimeSource()
            var requests = 0
            var status = HttpStatusCode.InternalServerError
            val http =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("", status)
                    },
                )
            try {
                val client = SponsorBlockClient(http, time)
                client.videoParts("video")
                time += 30.seconds
                client.videoParts("video")
                assertEquals(1, requests)

                status = HttpStatusCode.NotFound
                time += 31.seconds
                client.videoParts("video")
                assertEquals(2, requests)

                time += 4.minutes
                client.videoParts("video")
                assertEquals(2, requests)
            } finally {
                http.close()
            }
        }
}
