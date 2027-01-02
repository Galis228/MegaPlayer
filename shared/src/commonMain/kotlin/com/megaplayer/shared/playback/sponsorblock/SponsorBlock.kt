package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.crypto.DeviceCrypto
import com.megaplayer.shared.model.MusicVideoType
import com.megaplayer.shared.model.SongItem
import com.megaplayer.shared.model.parseMusicVideoType
import com.megaplayer.shared.network.ExpectedHttpFailureStatusCodes
import com.megaplayer.shared.network.createHttpClient
import com.megaplayer.shared.network.readTextLimited
import com.megaplayer.shared.settings.SponsorBlockBehavior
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

/** A part of a video that viewers marked, in milliseconds. A highlight starts and ends at the same moment. */
data class SponsorBlockPart(
    val range: LongRange,
    val category: String,
    /** By which the server knows the mark. */
    val uuid: String = "",
)

/** A part to leave, by itself or with a button. */
data class SponsorBlockStretch(
    val range: LongRange,
    val behavior: SponsorBlockBehavior,
)

private val leavingBehaviors = listOf(SponsorBlockBehavior.ALWAYS, SponsorBlockBehavior.ONCE, SponsorBlockBehavior.BUTTON)

/**
 * What to leave in a video. Where marks lie over each other, the one that asks less of the user comes first.
 * Marks shorter than [shortestMs] stay on the bar but are not skipped.
 */
fun List<SponsorBlockPart>.toLeave(
    behaviors: Map<String, SponsorBlockBehavior>,
    shortestMs: Long,
): List<SponsorBlockStretch> {
    val long = filter { it.category != SPONSOR_BLOCK_HIGHLIGHT && it.range.last - it.range.first >= shortestMs }
    return leavingBehaviors.flatMap { behavior ->
        long.toSkip(behaviors.filterValues { it == behavior }.keys).map { SponsorBlockStretch(it, behavior) }
    }
}

/** How long a video is without the parts that can be left. */
fun List<SponsorBlockStretch>.lengthWithout(durationMs: Long): Long {
    var watchedTo = 0L
    var left = 0L
    for (range in map { it.range }.sortedBy { it.first }) {
        // One reaching past the end belongs to another cut of the video.
        if (range.last > durationMs + 1_000) continue
        val from = maxOf(range.first, watchedTo)
        val to = minOf(range.last, durationMs)
        if (to > from) left += to - from
        watchedTo = maxOf(watchedTo, to)
    }
    return durationMs - left
}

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
            val highlight = category == SPONSOR_BLOCK_HIGHLIGHT
            val action = (segment["actionType"] as? JsonPrimitive)?.contentOrNull
            if (category !in sponsorBlockKindIds || action != if (highlight) "poi" else "skip") return@mapNotNull null
            val range = segment["segment"] as? JsonArray ?: return@mapNotNull null
            if (range.size != 2) return@mapNotNull null
            val start = (range[0] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
            val end = (range[1] as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
            if (!start.isFinite() || !end.isFinite() || start < 0 || end < start || end * 1000 >= Long.MAX_VALUE.toDouble()) {
                return@mapNotNull null
            }
            val ms = (start * 1000).toLong()..(end * 1000).toLong()
            val uuid = (segment["UUID"] as? JsonPrimitive)?.contentOrNull.orEmpty()
            SponsorBlockPart(ms, category.orEmpty(), uuid).takeIf { highlight || ms.last > ms.first }
        }.sortedBy { it.range.first }
}

internal fun List<SponsorBlockSegment>.skipTarget(
    positionMs: Long,
    durationMs: Long,
): Long? = firstOrNull { positionMs >= it.startMs && positionMs < it.endMs && (durationMs <= 0 || it.endMs <= durationMs) }?.endMs

class SponsorBlockClient internal constructor(
    private val httpClient: HttpClient,
    private val timeSource: TimeSource = TimeSource.Monotonic,
    private val server: () -> String = { SPONSOR_BLOCK_SERVER },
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

    /** The next question about [videoId] goes to the server: something was sent there. */
    suspend fun forget(videoId: String) = mutex.withLock { cache.keys.removeAll { it.endsWith("|$videoId") } }

    private suspend fun partsOrNull(videoId: String): List<SponsorBlockPart>? =
        mutex.withLock {
            val address = server()
            val key = "$address|$videoId"
            cache[key]?.let {
                val lifetime =
                    when {
                        it.parts == null -> SPONSOR_BLOCK_RETRY_DELAY
                        it.parts.isEmpty() -> 5.minutes
                        else -> 1.hours
                    }
                if (it.fetchedAt.elapsedNow() < lifetime) return@withLock it.parts
                cache.remove(key)
            }
            val parts =
                try {
                    val prefix =
                        DeviceCrypto.sha256(videoId.encodeToByteArray()).take(2).joinToString("") {
                            (it.toInt() and 0xff).toString(16).padStart(2, '0')
                        }
                    val response =
                        httpClient
                            .prepareGet("$address/api/skipSegments/$prefix") {
                                attributes.put(ExpectedHttpFailureStatusCodes, setOf(HttpStatusCode.NotFound.value))
                                sponsorBlockKindIds.forEach { parameter("category", it) }
                                parameter("actionType", "skip")
                                parameter("actionType", "poi")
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
            cache[key] = CachedSegments(parts, timeSource.markNow())
            parts
        }

    companion object {
        val shared: SponsorBlockClient by lazy { SponsorBlockClient(createHttpClient(), server = { sponsorBlockServer() }) }
    }
}
