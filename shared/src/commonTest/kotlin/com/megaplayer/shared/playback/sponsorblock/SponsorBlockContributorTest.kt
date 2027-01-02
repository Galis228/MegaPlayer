package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Nothing here reaches the network: the server is a fake one. */
class SponsorBlockContributorTest {
    private val userId = "b".repeat(40)
    private val requests = mutableListOf<HttpRequestData>()
    private var status = HttpStatusCode.OK
    private var answer = ""

    private fun withServer(
        id: String? = userId,
        block: suspend (SponsorBlockContributor) -> Unit,
    ) = runTest {
        val http =
            HttpClient(
                MockEngine { request ->
                    requests += request
                    respond(answer, status)
                },
            ) {
                install(HttpTimeout)
                expectSuccess = false
            }
        try {
            block(SponsorBlockContributor(http, { "https://example.org" }, { id }))
        } finally {
            http.close()
        }
    }

    @Test
    fun aMarkIsSentInSeconds() =
        withServer { contributor ->
            val reply = contributor.submit("video", 100_000, SponsorBlockDraft(1_500, 9_250, "intro"))
            assertEquals(SponsorBlockAnswer.DONE, reply.answer)
            val request = requests.single()
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("https://example.org/api/skipSegments", request.url.toString())
            val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
            assertEquals("video", body.getValue("videoID").jsonPrimitive.content)
            assertEquals(userId, body.getValue("userID").jsonPrimitive.content)
            val segment =
                body
                    .getValue("segments")
                    .jsonArray
                    .single()
                    .jsonObject
            assertEquals(listOf("1.5", "9.25"), segment.getValue("segment").jsonArray.map { it.jsonPrimitive.content })
            assertEquals("intro", segment.getValue("category").jsonPrimitive.content)
            assertEquals("skip", segment.getValue("actionType").jsonPrimitive.content)
        }

    @Test
    fun votesNameTheMark() =
        withServer { contributor ->
            contributor.vote("mark", up = false)
            contributor.voteCategory("mark", "filler")
            assertTrue(requests.all { it.url.encodedPath == "/api/voteOnSponsorTime" && it.url.parameters["UUID"] == "mark" })
            assertEquals("0", requests[0].url.parameters["type"])
            assertEquals("filler", requests[1].url.parameters["category"])
            assertNull(requests[1].url.parameters["type"])
        }

    @Test
    fun theAnswerOfTheServerIsUnderstood() =
        withServer { contributor ->
            val expected =
                mapOf(
                    HttpStatusCode.Conflict to SponsorBlockReply(SponsorBlockAnswer.ALREADY_THERE),
                    HttpStatusCode.TooManyRequests to SponsorBlockReply(SponsorBlockAnswer.TOO_OFTEN),
                    HttpStatusCode.Forbidden to SponsorBlockReply(SponsorBlockAnswer.REFUSED, "A rule"),
                    HttpStatusCode.BadGateway to SponsorBlockReply(SponsorBlockAnswer.NO_ANSWER),
                )
            answer = "A rule"
            expected.forEach { (code, reply) ->
                status = code
                assertEquals(reply, contributor.vote("mark", up = true))
            }
        }

    @Test
    fun nothingIsSentWithoutAnId() =
        withServer(id = null) { contributor ->
            assertEquals(SponsorBlockAnswer.NO_ANSWER, contributor.vote("mark", up = true).answer)
            assertEquals(0, requests.size)
        }

    @Test
    fun statsDoNotGiveTheSecretIdAway() =
        withServer { contributor ->
            answer = """{"segmentCount":3,"viewCount":70,"minutesSaved":12.5}"""
            assertEquals(SponsorBlockUserStats(3, 70, 12.5), contributor.stats(userId))
            assertFalse(userId in requests.single().url.toString())
        }

    @Test
    fun anIdIsMadeOnceAndKept() {
        val settings = Settings(MapSettings())
        val made = requireNotNull(sponsorBlockUserId(settings))
        assertTrue(isSponsorBlockUserId(made))
        assertEquals(made, sponsorBlockUserId(settings))
        assertEquals(made, settings.sponsorBlockUserId)
    }

    @Test
    fun whatTheServerWouldRefuseIsFoundBefore() {
        fun problem(
            start: Long,
            end: Long,
            category: String = "sponsor",
        ) = SponsorBlockDraft(start, end, category).problem(100_000)

        assertNull(problem(1_000, 2_000))
        assertEquals(SponsorBlockDraftProblem.TOO_SHORT, problem(2_000, 1_000))
        assertEquals(SponsorBlockDraftProblem.TOO_LONG, problem(0, 90_000))
        assertEquals(SponsorBlockDraftProblem.OUTSIDE, problem(50_000, 100_001))
        assertNull(problem(50_000, 50_000, SPONSOR_BLOCK_HIGHLIGHT))
    }
}
