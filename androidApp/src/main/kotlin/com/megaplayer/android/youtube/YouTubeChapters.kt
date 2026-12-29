package com.megaplayer.android.youtube

/** A named part of a video; it lasts until the next one. */
data class YouTubeChapter(
    val title: String,
    val startMs: Long,
    val thumbnail: String? = null,
)

internal object YouTubeChapters {
    private const val TIME = """(?:\d{1,2}:)?\d{1,2}:\d{2}"""
    private val MOMENT = Regex("""(?<![\d:.,/])$TIME(?![\d:])""")
    private val TIME_FIRST = Regex("""^[^\p{L}\p{N}]*($TIME)(?!\d|:\d)(?:\s*[-–—]\s*$TIME)?[^\p{L}\p{N}]*(.*)$""")
    private val TIME_LAST = Regex("""^(.*?)[\s(\[{:–—-]+($TIME)[)\]}\s.]*$""")

    /**
     * The times that the author wrote in the description, by the rules of YouTube: the first is 0:00, there are
     * at least three of them, they go up, and no part is shorter than ten seconds.
     */
    fun fromDescription(text: String): List<YouTubeChapter> {
        val lines = text.lines()
        return chapters(lines, TIME_FIRST, time = 1, title = 2).ifEmpty { chapters(lines, TIME_LAST, time = 2, title = 1) }
    }

    private fun chapters(
        lines: List<String>,
        pattern: Regex,
        time: Int,
        title: Int,
    ): List<YouTubeChapter> {
        val found =
            lines.mapNotNull { line ->
                val match = pattern.matchEntire(line.trim())?.groupValues ?: return@mapNotNull null
                val start = parseTime(match[time]) ?: return@mapNotNull null
                match[title].trim().takeIf(String::isNotEmpty)?.let { YouTubeChapter(it, start) }
            }
        val first = found.indexOfFirst { it.startMs == 0L }
        if (first < 0) return emptyList()
        // Times mentioned before the list or after its end do not belong to it.
        val list = mutableListOf(found[first])
        for (chapter in found.drop(first + 1)) {
            if (chapter.startMs <= list.last().startMs) break
            list += chapter
        }
        return list.takeIf { it.size >= 3 && it.zipWithNext().all { (a, b) -> b.startMs - a.startMs >= 10_000 } }.orEmpty()
    }

    /** The times written in a comment, as links to them. What lies past the end is not a place in the video. */
    fun moments(
        text: String,
        durationMs: Long?,
    ): List<YouTubeLink> =
        MOMENT
            .findAll(text)
            .mapNotNull { match ->
                val position = parseTime(match.value)?.takeIf { durationMs == null || it <= durationMs } ?: return@mapNotNull null
                YouTubeLink(match.range.first, match.range.last + 1, YouTubeLinkTarget.Moment(position))
            }.toList()

    /** "1:02:03" in milliseconds. */
    fun parseTime(text: String): Long? {
        val parts = text.trim().split(':').map { it.toLongOrNull() ?: return null }
        if (parts.size !in 2..3 || parts.drop(1).any { it >= 60 }) return null
        return parts.fold(0L) { total, part -> total * 60 + part } * 1000
    }
}

/** The list as the player needs it: in order, without repeats and without what lies past the end. */
internal fun List<YouTubeChapter>.within(durationMs: Long): List<YouTubeChapter> =
    filter { durationMs <= 0 || it.startMs < durationMs }
        .sortedBy { it.startMs }
        .distinctBy { it.startMs }
        .takeIf { it.size > 1 }
        .orEmpty()

internal fun List<YouTubeChapter>.indexAt(positionMs: Long): Int = indexOfLast { it.startMs <= positionMs }
