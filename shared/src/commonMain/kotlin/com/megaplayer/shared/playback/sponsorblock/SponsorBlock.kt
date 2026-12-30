package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.crypto.DeviceCrypto
import com.megaplayer.shared.model.MusicVideoType
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.parseMusicVideoType
import com.megaplayer.shared.network.ExpectedHttpFailureStatusCodes
import com.megaplayer.shared.network.createHttpClient
import com.megaplayer.shared.network.readTextLimited
import com.megaplayer.shared.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Everything viewers mark that can be skipped, in the order the settings show it. */
val sponsorBlockCategoryIds = listOf("sponsor", "selfpromo", "interaction", "intro", "outro", "preview", "filler", "music_offtopic")

/** What the user wants to be skipped, in videos and podcasts alike. */
fun chosenSponsorBlockCategories(saved: String = Settings.shared.sponsorBlockCategories): Set<String> =
    saved.split(',').filterTo(linkedSetOf()) { it in sponsorBlockCategoryIds }

/** A part of a video that viewers marked, in milliseconds. */
data class SponsorBlockPart(
    val range: LongRange,
    val category: String,
)

/** The parts of the [chosen] categories in order. Those that touch become one, so that nothing is skipped twice. */
fun List<SponsorBlockPart>.toSkip(chosen: Set<String>): List<LongRange> {
    val merged = mutableListOf<LongRange>()
    for (range in filter { it.category in chosen }.map { it.range }.sortedBy { it.first }) {
        val previous = merged.lastOrNull()
        if (previous != null && range.first <= previous.last) {
            merged[merged.lastIndex] = previous.first..maxOf(previous.last, range.last)
        } else {
            merged += range
        }
    }
    return merged
}

private const val MAX_RESPONSE_BYTES = 1024 * 1024
private const val MAX_SEGMENTS_PER_VIDEO = 1000

/** How long a failed request is remembered, so that a lost connection does not cause a stream of them. */
internal val SPONSOR_BLOCK_RETRY_DELAY = 1.minutes

internal fun canSkipPodcastSegments(
    song: SongItem?,
    enabled: Boolean,
): Boolean =
    enabled && song != null && !song.isLocal && !song.isUploaded && !song.id.startsWith("local_") &&
        parseMusicVideoType(song.musicVideoType) == MusicVideoType.PODCAST_EPISODE

internal data class SponsorBlockSegment(
    val startMs: Long,
    val endMs: Long,
)

internal fun parseSponsorBlockSegments(
    body: String,
    videoId: String,
): List<SponsorBlockPart> {
    if (body.length > MAX_RESPONSE_BYTES) return emptyList()
    val videos = Json.parseToJsonElement(body) as? JsonArray ?: return emptyList()
    val video = videos.filterIsInstance<JsonObject>().firstOrNull { (it["videoID"] as? JsonPrimitive)?.contentOrNull == videoId }
    val segments = video?.get("segments") as? JsonArray ?: return emptyList()
    if (segments.size > MAX_SEGMENTS_PER_VIDEO) return emptyList()
    return segments
        .mapNotNull { element ->
            val segment = element as? JsonObject ?: return@mapNotNull null
            val category = (segment["category"] as? JsonPrimitive)?.contentOrNull
            if (category !in sponsorBlockCategoryIds || (segment["actionType"] as? JsonPrimitive)?.contentOrNull != "skip") {
                return@mapNotNull null
            }
            val range = segment["segment"] as? JsonArray ?: return@mapNotNull null
            if (range.size != 2) return@mapNotNull null
            val start = (range[0] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
            val end = (range[1] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
            if (!start.isFinite() || !end.isFinite() || start < 0 || end <= start || end * 1000 >= Long.MAX_VALUE.toDouble()) {
                return@mapNotNull null
            }
            val ms = (start * 1000).toLong()..(end * 1000).toLong()
            SponsorBlockPart(ms, category.orEmpty()).takeIf { ms.last > ms.first }
        }.sortedBy { it.range.first }
}

internal fun List<SponsorBlockSegment>.skipTarget(
    positionMs: Long,
    durationMs: Long,
): Long? = firstOrNull { positionMs >= it.startMs && positionMs < it.endMs && (durationMs <= 0 || it.endMs <= durationMs) }?.endMs

class SponsorBlockClient internal constructor(
    private val httpClient: HttpClient,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {
    private data class CachedSegments(
        /** Null when the server could not be asked, which says nothing about the video. */
        val parts: List<SponsorBlockPart>?,
        val fetchedAt: TimeMark,
    )

    private val cache = mutableMapOf<String, CachedSegments>()
    private val mutex = Mutex()

    /** Null when the server could not be asked; it can be asked again after [SPONSOR_BLOCK_RETRY_DELAY]. */
    internal suspend fun segments(
        song: SongItem?,
        enabled: Boolean,
        categories: Set<String>,
    ): List<SponsorBlockSegment>? {
        if (!canSkipPodcastSegments(song, enabled)) return emptyList()
        return partsOrNull(requireNotNull(song).id)?.toSkip(categories)?.map { SponsorBlockSegment(it.first, it.last) }
    }

    /** The parts of a YouTube video that viewers marked, of every category: the choice may change while it plays. */
    suspend fun videoParts(videoId: String): List<SponsorBlockPart> = partsOrNull(videoId).orEmpty()

    private suspend fun partsOrNull(videoId: String): List<SponsorBlockPart>? =
        mutex.withLock {
            cache[videoId]?.let {
                val lifetime =
                    when {
                        it.parts == null -> SPONSOR_BLOCK_RETRY_DELAY
                        it.parts.isEmpty() -> 5.minutes
                        else -> 1.hours
                    }
                if (it.fetchedAt.elapsedNow() < lifetime) return@withLock it.parts
                cache.remove(videoId)
            }
            val parts =
                try {
                    val prefix =
                        DeviceCrypto.sha256(videoId.encodeToByteArray()).take(2).joinToString("") {
                            (it.toInt() and 0xff).toString(16).padStart(2, '0')
                        }
                    val response =
                        httpClient
                            .prepareGet("https://sponsor.ajay.app/api/skipSegments/$prefix") {
                                attributes.put(ExpectedHttpFailureStatusCodes, setOf(HttpStatusCode.NotFound.value))
                                sponsorBlockCategoryIds.forEach { parameter("category", it) }
                                parameter("actionType", "skip")
                                timeout { requestTimeoutMillis = 5_000 }
                            }.readTextLimited(MAX_RESPONSE_BYTES)
                    when (response.status) {
                        HttpStatusCode.OK -> response.body?.let { parseSponsorBlockSegments(it, videoId) }.orEmpty()
                        HttpStatusCode.NotFound -> emptyList()
                        else -> null
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            if (cache.size >= 64) cache.remove(cache.keys.first())
            cache[videoId] = CachedSegments(parts, timeSource.markNow())
            parts
        }

    companion object {
        val shared: SponsorBlockClient by lazy { SponsorBlockClient(createHttpClient()) }
    }
}
