package com.megaplayer.android.youtube

import androidx.compose.runtime.mutableStateMapOf
import com.megaplayer.shared.state.GlobalYouTube
import com.megaplayer.shared.utils.Logger
import com.metrolist.innertubex.youtube.Storyboard
import com.metrolist.innertubex.youtube.YouTubePages
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Small frames of a whole video, drawn on sheets of [columns] x [rows]. */
data class YouTubeStoryboardLevel(
    /** The address of a sheet with "$M" in place of its number; a level with a single sheet may have no "$M". */
    val urlTemplate: String,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameCount: Int,
    val columns: Int,
    val rows: Int,
    val intervalMs: Long,
) {
    data class Cell(
        val sheet: Int,
        val column: Int,
        val row: Int,
    )

    private val framesPerSheet = columns * rows
    val sheetCount: Int = (frameCount + framesPerSheet - 1) / framesPerSheet

    /** Where the frame of [positionMs] is. The end of the video belongs to the last frame. */
    fun cellAt(positionMs: Long): Cell {
        val frame = (positionMs / intervalMs).coerceIn(0L, frameCount - 1L).toInt()
        val inSheet = frame % framesPerSheet
        return Cell(frame / framesPerSheet, inSheet % columns, inSheet / columns)
    }

    fun sheetUrl(sheet: Int): String = urlTemplate.replace("\$M", sheet.toString())
}

data class YouTubeStoryboard(
    /** The frames that are shown. */
    val sharp: YouTubeStoryboardLevel,
    /** The whole video on one sheet: something to show until the sharp frames are there. */
    val rough: YouTubeStoryboardLevel? = null,
) {
    companion object {
        /** More than this is only traffic for a picture as small as a preview. */
        private const val MAX_FRAME_SIDE = 340

        /**
         * [spec] is an address and then the levels, divided by "|". The address has "$L" for the level and "$N" for the
         * name of the sheet; a level is "width#height#frames#columns#rows#interval#name#signature".
         */
        fun parse(
            spec: String,
            durationMs: Long,
        ): YouTubeStoryboard? {
            val parts = spec.split('|')
            val address = parts.first().takeIf { it.startsWith("https://") } ?: return null
            val levels = parts.drop(1).mapIndexedNotNull { number, level -> level(address, number, level, durationMs) }
            val bySize = levels.sortedBy { it.frameWidth * it.frameHeight }
            val sharp = bySize.lastOrNull { maxOf(it.frameWidth, it.frameHeight) <= MAX_FRAME_SIDE } ?: bySize.firstOrNull() ?: return null
            return YouTubeStoryboard(sharp, bySize.lastOrNull { it.sheetCount == 1 && it != sharp })
        }

        private fun level(
            address: String,
            number: Int,
            level: String,
            durationMs: Long,
        ): YouTubeStoryboardLevel? {
            val fields = level.split('#')
            if (fields.size < 8) return null
            val sizes = fields.take(5).map { field -> field.toIntOrNull()?.takeIf { it > 0 } ?: return null }
            val (width, height, frames, columns, rows) = sizes
            // The first level spreads its frames over the whole video and says 0 here.
            val interval = fields[5].toLongOrNull()?.takeIf { it > 0 } ?: (durationMs / frames).takeIf { it > 0 } ?: return null
            val url = address.replace("\$L", number.toString()).replace("\$N", fields[6])
            return YouTubeStoryboardLevel(
                urlTemplate = url + (if ('?' in url) "&" else "?") + "sigh=" + fields[7],
                frameWidth = width,
                frameHeight = height,
                frameCount = frames,
                columns = columns,
                rows = rows,
                intervalMs = interval,
            )
        }
    }
}

/** The preview frames of the videos watched lately. */
object YouTubeStoryboards {
    private const val KEPT = 20

    val boards = mutableStateMapOf<String, YouTubeStoryboard>()

    private val asked = HashSet<String>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val pages by lazy { YouTubePages(GlobalYouTube.innerTube) }

    /** Takes the frames out of an answer about [videoId] that was asked for something else. */
    internal fun offer(
        videoId: String,
        found: YouTubeStoryboard?,
    ) {
        if (found != null) scope.launch { keep(videoId, found) }
    }

    /**
     * Asks for the frames, once for a video. The answer with the streams is requested without them, so a video
     * that nothing else has asked about needs this small request (about 3 kB) when somebody is about to seek.
     */
    internal fun load(videoId: String) {
        if (videoId in boards || !asked.add(videoId)) return
        scope.launch {
            try {
                pages.playerExtras(videoId).storyboard?.let { keep(videoId, it.toBoard()) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                asked -= videoId
                Logger.w("YouTubeStoryboard", "Preview frames not found: ${error::class.simpleName}")
            }
        }
    }

    private fun keep(
        videoId: String,
        board: YouTubeStoryboard,
    ) {
        // The answer with the rough frames is the better one.
        if (boards[videoId]?.rough != null) return
        if (boards.size >= KEPT) {
            boards.clear()
            asked.clear()
        }
        boards[videoId] = board
    }

    private fun Storyboard.toBoard() =
        YouTubeStoryboard(YouTubeStoryboardLevel(urlTemplate, frameWidth, frameHeight, frameCount, columns, rows, intervalMs))
}
