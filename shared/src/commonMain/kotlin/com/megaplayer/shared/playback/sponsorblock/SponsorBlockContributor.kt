package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.BuildConfig
import com.megaplayer.shared.crypto.DeviceCrypto
import com.megaplayer.shared.network.ExpectedHttpFailureStatusCodes
import com.megaplayer.shared.network.createHttpClient
import com.megaplayer.shared.network.readTextLimited
import com.megaplayer.shared.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** A mark the user is making. For a highlight only the start counts. */
data class SponsorBlockDraft(
    val startMs: Long,
    val endMs: Long,
    val category: String,
)

enum class SponsorBlockDraftProblem { OUTSIDE, TOO_SHORT, TOO_LONG }

/** What the server would refuse, found before anything is sent. */
fun SponsorBlockDraft.problem(durationMs: Long): SponsorBlockDraftProblem? {
    val highlight = category == SPONSOR_BLOCK_HIGHLIGHT
    return when {
        durationMs <= 0 || startMs !in 0..durationMs -> SponsorBlockDraftProblem.OUTSIDE
        highlight -> null
        endMs > durationMs -> SponsorBlockDraftProblem.OUTSIDE
        endMs - startMs < 1_000 -> SponsorBlockDraftProblem.TOO_SHORT
        endMs - startMs > durationMs * 8 / 10 -> SponsorBlockDraftProblem.TOO_LONG
        else -> null
    }
}

enum class SponsorBlockAnswer { DONE, ALREADY_THERE, REFUSED, TOO_OFTEN, NO_ANSWER }

data class SponsorBlockReply(
    val answer: SponsorBlockAnswer,
    /** What the server says about a refusal: a rule, or a warning from its moderators. */
    val reason: String? = null,
)

/** What the server knows about the marks of the user. */
data class SponsorBlockUserStats(
    val segments: Long,
    val views: Long,
    val minutesSaved: Double,
)

private const val MIN_USER_ID_LENGTH = 30
private const val MAX_REPLY_BYTES = 256 * 1024
private const val MAX_REASON_LENGTH = 300
private const val PUBLIC_ID_ROUNDS = 5_000
private val expectedRefusals = setOf(400, 403, 404, 409, 429)

fun isSponsorBlockUserId(text: String): Boolean =
    text.length in MIN_USER_ID_LENGTH..256 && text.none { it.isWhitespace() || it.isISOControl() }

private fun ByteArray.toHex(): String = joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

/** The secret ID marks and votes are sent under, made at random when there is none. Null while the saved one cannot be read. */
fun sponsorBlockUserId(settings: Settings = Settings.shared): String? {
    if (settings.credentialsPending) return null
    settings.sponsorBlockUserId.takeIf(::isSponsorBlockUserId)?.let { return it }
    return DeviceCrypto.secureRandomBytes(20).toHex().also { settings.sponsorBlockUserId = it }
}

/** The name the server shows to others: it does not lead back to the secret [userId]. */
internal fun publicSponsorBlockId(userId: String): String {
    var hash = userId
    repeat(PUBLIC_ID_ROUNDS) { hash = DeviceCrypto.sha256(hash.encodeToByteArray()).toHex() }
    return hash
}

/** Sends the marks and votes of the user to SponsorBlock. Used only after the user has agreed to it. */
class SponsorBlockContributor internal constructor(
    private val httpClient: HttpClient,
    private val server: () -> String,
    private val userId: () -> String?,
) {
    suspend fun submit(
        videoId: String,
        durationMs: Long,
        draft: SponsorBlockDraft,
    ): SponsorBlockReply {
        val id = userId() ?: return SponsorBlockReply(SponsorBlockAnswer.NO_ANSWER)
        val highlight = draft.category == SPONSOR_BLOCK_HIGHLIGHT
        val body =
            buildJsonObject {
                put("videoID", videoId)
                put("userID", id)
                put("userAgent", "MegaPlayer/${BuildConfig.APP_VERSION}")
                put("service", "YouTube")
                put("videoDuration", durationMs / 1000.0)
                putJsonArray("segments") {
                    addJsonObject {
                        putJsonArray("segment") {
                            add(draft.startMs / 1000.0)
                            add((if (highlight) draft.startMs else draft.endMs) / 1000.0)
                        }
                        put("category", draft.category)
                        put("actionType", if (highlight) "poi" else "skip")
                        put("description", "")
                    }
                }
            }
        return post("skipSegments") { setBody(TextContent(body.toString(), ContentType.Application.Json)) }
    }

    suspend fun vote(
        uuid: String,
        up: Boolean,
    ): SponsorBlockReply = vote(uuid) { parameter("type", if (up) 1 else 0) }

    /** Tells that a mark is right but of another kind. */
    suspend fun voteCategory(
        uuid: String,
        category: String,
    ): SponsorBlockReply = vote(uuid) { parameter("category", category) }

    private suspend fun vote(
        uuid: String,
        choice: HttpRequestBuilder.() -> Unit,
    ): SponsorBlockReply {
        val id = userId() ?: return SponsorBlockReply(SponsorBlockAnswer.NO_ANSWER)
        return post("voteOnSponsorTime") {
            parameter("UUID", uuid)
            parameter("userID", id)
            choice()
        }
    }

    /** Null when the server could not be asked. Only the public name of the user is sent. */
    suspend fun stats(savedUserId: String): SponsorBlockUserStats? {
        val publicId = withContext(Dispatchers.Default) { publicSponsorBlockId(savedUserId) }
        return quietly {
            val response =
                httpClient
                    .prepareGet("${server()}/api/userInfo") {
                        expectRefusals()
                        parameter("publicUserID", publicId)
                        parameter("values", """["segmentCount","viewCount","minutesSaved"]""")
                    }.readTextLimited(MAX_REPLY_BYTES)
            if (response.status.value != 200) return@quietly null
            val answer = response.body?.let { Json.parseToJsonElement(it) } as? JsonObject ?: return@quietly null

            fun number(name: String) = answer[name] as? JsonPrimitive
            SponsorBlockUserStats(
                segments = number("segmentCount")?.longOrNull ?: 0,
                views = number("viewCount")?.longOrNull ?: 0,
                minutesSaved = number("minutesSaved")?.doubleOrNull ?: 0.0,
            )
        }
    }

    private suspend fun post(
        path: String,
        block: HttpRequestBuilder.() -> Unit,
    ): SponsorBlockReply =
        quietly {
            val response =
                httpClient
                    .preparePost("${server()}/api/$path") {
                        expectRefusals()
                        block()
                    }.readTextLimited(MAX_REPLY_BYTES)
            when (response.status.value) {
                in 200..299 -> SponsorBlockReply(SponsorBlockAnswer.DONE)
                409 -> SponsorBlockReply(SponsorBlockAnswer.ALREADY_THERE)
                429 -> SponsorBlockReply(SponsorBlockAnswer.TOO_OFTEN)
                in 400..499 -> SponsorBlockReply(SponsorBlockAnswer.REFUSED, response.body?.asReason())
                else -> SponsorBlockReply(SponsorBlockAnswer.NO_ANSWER)
            }
        } ?: SponsorBlockReply(SponsorBlockAnswer.NO_ANSWER)

    private fun HttpRequestBuilder.expectRefusals() {
        attributes.put(ExpectedHttpFailureStatusCodes, expectedRefusals)
        timeout { requestTimeoutMillis = 15_000 }
    }

    private suspend fun <T> quietly(block: suspend () -> T?): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    companion object {
        val shared: SponsorBlockContributor by lazy {
            SponsorBlockContributor(createHttpClient(), { sponsorBlockServer() }, { sponsorBlockUserId() })
        }
    }
}

/** Plain words only: an error page of a proxy says nothing to the user. */
private fun String.asReason(): String? = trim().takeIf { it.isNotEmpty() && !it.startsWith("<") }?.take(MAX_REASON_LENGTH)
