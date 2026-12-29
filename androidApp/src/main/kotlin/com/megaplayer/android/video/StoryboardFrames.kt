package com.megaplayer.android.video

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.megaplayer.android.youtube.YouTubeStoryboard
import com.megaplayer.android.youtube.YouTubeStoryboardLevel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.abs
import kotlin.math.roundToInt
import coil3.size.Size as ImageSize

/** A piece of a sheet. */
internal class StoryboardFrame(
    val sheet: ImageBitmap,
    val offset: IntOffset,
    val size: IntSize,
)

/** The sheets of one video around the place somebody seeks to. Moving over a sheet only draws another piece of it. */
internal class StoryboardFrames(
    val board: YouTubeStoryboard,
    private val load: suspend (url: String) -> ImageBitmap?,
) {
    constructor(board: YouTubeStoryboard, context: Context) : this(board, { url -> loadSheet(context, url) })

    private val sheets = mutableStateMapOf<Int, ImageBitmap>()
    private var rough by mutableStateOf<ImageBitmap?>(null)
    private var last: StoryboardFrame? = null

    // Several chapters often stand on one sheet; the second to ask then finds it in the cache.
    private val loading = Mutex()

    /** While the right sheet is on its way, a rough frame or the one shown before stands in for it. */
    fun frameAt(positionMs: Long): StoryboardFrame? {
        val cell = board.sharp.cellAt(positionMs)
        val sharp = sheets[cell.sheet]?.let { cut(it, board.sharp, cell) }
        val stand = sharp ?: rough?.let { sheet -> board.rough?.let { cut(sheet, it, it.cellAt(positionMs)) } }
        return (stand ?: last).also { last = it }
    }

    /** Keeps the sheet of [wanted] and its neighbours at hand for as long as it runs. */
    suspend fun follow(wanted: () -> Long?) =
        coroutineScope {
            fun sheet() = wanted()?.let { board.sharp.cellAt(it).sheet }
            if (rough == null) launch { rough = board.rough?.let { sheet(it, 0) } }
            // A quick finger passes many sheets: one is loaded to the end, then the one the finger is at by now.
            snapshotFlow { sheet() }.filterNotNull().conflate().collect { current ->
                for (number in listOf(current, current + 1, current - 1)) {
                    if (number in sheets || number !in 0 until board.sharp.sheetCount) continue
                    if (number != current && sheet() != current) break
                    sheet(board.sharp, number)?.let { sheets[number] = it }
                }
                if (current in sheets) sheets.keys.filter { abs(it - current) > 1 }.forEach(sheets::remove)
            }
        }

    /** One frame for a list of chapters. */
    suspend fun single(positionMs: Long): StoryboardFrame? {
        val cell = board.sharp.cellAt(positionMs)
        return sheet(board.sharp, cell.sheet)?.let { cut(it, board.sharp, cell) }
    }

    private suspend fun sheet(
        level: YouTubeStoryboardLevel,
        number: Int,
    ): ImageBitmap? = loading.withLock { load(level.sheetUrl(number)) }
}

/** The last sheet is cut off after its last row, so a frame may be missing from it. */
internal fun cut(
    sheet: ImageBitmap,
    level: YouTubeStoryboardLevel,
    cell: YouTubeStoryboardLevel.Cell,
): StoryboardFrame? {
    val offset = IntOffset(cell.column * level.frameWidth, cell.row * level.frameHeight)
    val size = IntSize(minOf(level.frameWidth, sheet.width - offset.x), minOf(level.frameHeight, sheet.height - offset.y))
    return StoryboardFrame(sheet, offset, size).takeIf { size.width > 0 && size.height > 0 }
}

internal fun DrawScope.drawFrame(frame: StoryboardFrame?) {
    if (frame == null) return
    drawImage(
        image = frame.sheet,
        srcOffset = frame.offset,
        srcSize = frame.size,
        dstSize = size.toIntSize(),
        filterQuality = FilterQuality.Medium,
    )
}

private fun Size.toIntSize() = IntSize(width.roundToInt(), height.roundToInt())

private suspend fun loadSheet(
    context: Context,
    url: String,
): ImageBitmap? {
    val request =
        ImageRequest
            .Builder(context)
            .data(url)
            // Frames are found by their pixels, so the sheet must not be made smaller.
            .size(ImageSize.ORIGINAL)
            .build()
    return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()?.asImageBitmap()
}
