package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.settings.SponsorBlockBehavior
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
    fun everyKindIsLeftInItsOwnWay() {
        val parts =
            listOf(
                SponsorBlockPart(0L..1_000L, "sponsor"),
                SponsorBlockPart(10_000L..20_000L, "sponsor"),
                SponsorBlockPart(15_000L..25_000L, "intro"),
                SponsorBlockPart(30_000L..40_000L, "outro"),
                SponsorBlockPart(50_000L..50_000L, SPONSOR_BLOCK_HIGHLIGHT),
            )
        val behaviors =
            mapOf(
                "sponsor" to SponsorBlockBehavior.ALWAYS,
                "intro" to SponsorBlockBehavior.BUTTON,
                "outro" to SponsorBlockBehavior.MARK,
                SPONSOR_BLOCK_HIGHLIGHT to SponsorBlockBehavior.BUTTON,
            )
        val stretches = parts.toLeave(behaviors, shortestMs = 2_000)
        assertEquals(
            listOf(
                SponsorBlockStretch(10_000L..20_000L, SponsorBlockBehavior.ALWAYS),
                SponsorBlockStretch(15_000L..25_000L, SponsorBlockBehavior.BUTTON),
            ),
            stretches,
        )
        // What lies over each other is counted once.
        assertEquals(45_000L, stretches.lengthWithout(60_000))
    }

    @Test
    fun readsPartsAndTheMainMoment() {
        val body =
            """
            [{"videoID":"other","segments":[]},{"videoID":"video","segments":[
            {"segment":[30.5,30.5],"category":"poi_highlight","actionType":"poi","UUID":"b"},
            {"segment":[1,2.5],"category":"hook","actionType":"skip","UUID":"a"},
            {"segment":[3,4],"category":"sponsor","actionType":"mute","UUID":"c"},
            {"segment":[5,5],"category":"sponsor","actionType":"skip","UUID":"d"}]}]
            """.trimIndent()
        assertEquals(
            listOf(SponsorBlockPart(1_000L..2_500L, "hook", "a"), SponsorBlockPart(30_500L..30_500L, SPONSOR_BLOCK_HIGHLIGHT, "b")),
            parseSponsorBlockSegments(body, "video"),
        )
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
