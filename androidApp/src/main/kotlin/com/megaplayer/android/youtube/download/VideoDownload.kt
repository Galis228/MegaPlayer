package com.megaplayer.android.youtube.download

import com.megaplayer.android.youtube.YouTubeVideo
import com.megaplayer.android.youtube.qualityStep
import kotlinx.serialization.Serializable
import java.util.Locale

enum class DownloadState { Queued, Running, Done, Failed }

/** Why a video could not be saved, in words for the person who asked for it. */
enum class DownloadError(
    val text: String,
) {
    Live("Прямой эфир скачать нельзя. Когда он закончится и появится запись, попробуйте снова."),
    Unavailable("YouTube не отдаёт это видео: оно закрыто автором, платное или недоступно в вашей стране."),
    AgeRestricted("Это видео с ограничением по возрасту, YouTube не даёт его скачать."),
    NoFile("Это видео можно смотреть только онлайн: YouTube не отдаёт его файлом."),
    NoSpace("На телефоне не хватает места. Освободите его и нажмите «Повторить»."),
    Network("Связь с YouTube всё время прерывалась. Скачанная часть сохранена."),
    Missing("Файл пропал с телефона. Скачайте видео заново."),
}

/** Ends a download that trying again right away would not help. */
class DownloadException(
    val error: DownloadError,
    cause: Throwable? = null,
) : Exception(error.name, cause)

/** What a saved file holds. Some videos come as one file with both the picture and the sound. */
enum class PartKind(
    val fileName: String,
) {
    Audio("audio"),
    Video("video"),
    Both("video"),
}

/** Tells one encoding of a video from another: only the same one can be continued from the middle. */
@Serializable
data class StreamFormat(
    val itag: Int,
    val lastModified: Long = 0,
    val size: Long? = null,
    val mimeType: String? = null,
) {
    fun sameFileAs(other: StreamFormat): Boolean =
        itag == other.itag &&
            (lastModified == other.lastModified || lastModified == 0L || other.lastModified == 0L) &&
            (size == null || other.size == null || size == other.size)
}

@Serializable
data class DownloadPart(
    val kind: PartKind,
    val format: StreamFormat,
    val received: Long = 0,
    /** How much of the video [received] covers, known only for streams served in pieces of time. */
    val positionMs: Long = 0,
    val done: Boolean = false,
)

@Serializable
data class VideoDownload(
    val video: YouTubeVideo,
    /** The chosen quality; null saves the sound alone. */
    val height: Int?,
    val state: DownloadState = DownloadState.Queued,
    val error: DownloadError? = null,
    val transfer: Transfer = Transfer(),
    /** The size shown before the real one is known. */
    val expectedBytes: Long? = null,
    /** The author's text, to be read without internet; null until it is known. */
    val description: String? = null,
    val hasCover: Boolean = false,
    val addedAt: Long = 0,
    /** [height] as YouTube names the quality; a guess in downloads made before it was kept. */
    val step: Int? = height?.let { qualityStep(it) },
) {
    val id: String get() = video.id
    val audioOnly: Boolean get() = height == null
    val active: Boolean get() = state == DownloadState.Queued || state == DownloadState.Running

    /** "720p" or "Только звук". */
    val quality: String get() = qualityName(pictureStep)

    /** The quality of the saved picture; null when there is only sound. */
    val pictureStep: Int?
        get() = if (audioOnly) null else transfer.step ?: transfer.height?.takeIf { it != height }?.let { qualityStep(it) } ?: step
}

/** What has been received so far. */
@Serializable
data class Transfer(
    val parts: List<DownloadPart> = emptyList(),
    val durationMs: Long = 0,
    /** The quality that YouTube really had. */
    val height: Int? = null,
    val step: Int? = null,
) {
    val received: Long get() = parts.sumOf { it.received }
    val total: Long? get() = parts.takeIf { it.isNotEmpty() }?.map { it.format.size ?: return null }?.sum()

    /** From 0 to 1, or null when there is nothing to tell it by. */
    val progress: Float?
        get() {
            if (parts.isEmpty()) return 0f
            val total = total
            if (total != null && total > 0) return (received.toFloat() / total).coerceIn(0f, 1f)
            if (durationMs <= 0) return null
            return parts.map { if (it.done) 1f else (it.positionMs.toFloat() / durationMs).coerceIn(0f, 1f) }.average().toFloat()
        }

    fun with(part: DownloadPart): Transfer = copy(parts = parts.map { if (it.kind == part.kind) part else it })

    /**
     * Fits what is already saved to the files YouTube offers now. A finished part stays as it is, and one of another
     * encoding starts over.
     */
    fun adopt(offered: List<Pair<PartKind, StreamFormat>>): Transfer {
        val muxed = offered.any { it.first == PartKind.Both }
        // Both and Video share a file name, so a change from one to the other cannot keep it.
        val saved = parts.filter { muxed == (it.kind == PartKind.Both) }
        return copy(
            parts =
                offered.map { (kind, format) ->
                    val old = saved.firstOrNull { it.kind == kind }
                    when {
                        old == null -> DownloadPart(kind, format)
                        old.done -> old
                        old.format.sameFileAs(format) -> old.copy(format = format.copy(size = format.size ?: old.format.size))
                        else -> DownloadPart(kind, format)
                    }
                },
        )
    }

    /** Whether [adopt] would throw away something already received. */
    fun losesTo(offered: List<Pair<PartKind, StreamFormat>>): Boolean = adopt(offered).received < received
}

data class DownloadOption(
    /** Null is the sound alone. */
    val height: Int?,
    val bytes: Long?,
    /** False when the size is only a guess. */
    val exact: Boolean,
    /** [height] as YouTube names the quality. */
    val step: Int? = height?.let { qualityStep(it) },
)

/** What is known about a video's files before downloading them. */
data class StreamFacts(
    val heights: List<Int>,
    val videoBytes: Map<Int, Long>,
    val audioBytes: Long?,
    val durationMs: Long,
    val stepOf: (height: Int) -> Int = { qualityStep(it) },
)

/** Typical video bitrates of YouTube in kbit/s, for the qualities whose size it does not tell. */
private val typicalBitrates =
    listOf(144 to 90, 240 to 170, 360 to 350, 480 to 650, 720 to 1_300, 1080 to 2_600, 1440 to 7_000, 2160 to 14_000)

private fun typicalBitrate(height: Int): Int = (typicalBitrates.firstOrNull { height <= it.first } ?: typicalBitrates.last()).second

/** The choices for a download from the best quality down, with the sound alone at the end. */
fun downloadOptions(facts: StreamFacts): List<DownloadOption> {
    val heights = (facts.heights + facts.videoBytes.keys).filter { it > 0 }.sortedDescending().distinctBy(facts.stepOf)
    val videos =
        heights.map { height ->
            val step = facts.stepOf(height)
            val known = facts.videoBytes[height]
            // The nearest quality of a known size tells whether this video is a quiet lecture or a noisy game.
            val sample = facts.videoBytes.entries.minByOrNull { kotlin.math.abs(it.key - height) }
            val video =
                when {
                    known != null -> known
                    sample != null -> sample.value * typicalBitrate(step) / typicalBitrate(facts.stepOf(sample.key))
                    facts.durationMs > 0 -> facts.durationMs * typicalBitrate(step) / 8
                    else -> null
                }
            DownloadOption(height, video?.plus(facts.audioBytes ?: 0), exact = known != null && facts.audioBytes != null, step = step)
        }
    return videos + DownloadOption(null, facts.audioBytes, exact = facts.audioBytes != null)
}

fun qualityName(step: Int?): String = if (step == null) "Только звук" else "${step}p"

/** Space left untouched so that the phone itself goes on working. */
const val SPARE_BYTES = 100_000_000L

fun fitsInto(
    freeBytes: Long,
    neededBytes: Long,
): Boolean = freeBytes - neededBytes >= SPARE_BYTES

/** "1,2 ГБ", "340 МБ" */
fun sizeText(bytes: Long): String =
    when {
        bytes >= 1_000_000_000 -> String.format(Locale.forLanguageTag("ru"), "%.1f ГБ", bytes / 1e9)
        bytes >= 1_000_000 -> "${bytes / 1_000_000} МБ"
        else -> "${(bytes / 1_000).coerceAtLeast(if (bytes > 0) 1 else 0)} КБ"
    }

fun List<VideoDownload>.nextQueued(): VideoDownload? = filter { it.state == DownloadState.Queued }.minByOrNull { it.addedAt }

/**
 * Whether to play the saved files instead of asking YouTube. Sound alone replaces a video only when it was asked for or
 * there is nothing else to play.
 */
fun VideoDownload.replacesStream(
    audioOnly: Boolean,
    online: Boolean,
    chosen: Boolean,
): Boolean = state == DownloadState.Done && (!this.audioOnly || audioOnly || !online || chosen)
