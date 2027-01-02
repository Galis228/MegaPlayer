package com.megaplayer.shared.settings

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.put
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class VideoButtonRow { TOP, CENTER, BOTTOM }

/**
 * The buttons over a video in full screen, in the order of their rows. [id] is what is saved, so it must never change.
 * Sizes are in dp.
 */
enum class VideoButton(
    val id: String,
    val row: VideoButtonRow,
    val baseSize: Float,
    val baseIcon: Float,
    /** Stands at the right end of its row. */
    val atEnd: Boolean = false,
) {
    BACK("back", VideoButtonRow.TOP, 48f, 24f),
    SPEED("speed", VideoButtonRow.TOP, 40f, 20f, atEnd = true),
    AUDIO_TRACK("audioTrack", VideoButtonRow.TOP, 40f, 20f, atEnd = true),
    CAPTIONS("captions", VideoButtonRow.TOP, 40f, 20f, atEnd = true),
    QUEUE("queue", VideoButtonRow.TOP, 40f, 20f, atEnd = true),
    MORE("more", VideoButtonRow.TOP, 40f, 20f, atEnd = true),
    PREVIOUS("previous", VideoButtonRow.CENTER, 40f, 22f),
    STEP_BACK("stepBack", VideoButtonRow.CENTER, 40f, 22f),
    PLAY("play", VideoButtonRow.CENTER, 56f, 28f),
    STEP_FORWARD("stepForward", VideoButtonRow.CENTER, 40f, 22f),
    NEXT("next", VideoButtonRow.CENTER, 40f, 22f),
    LOCK("lock", VideoButtonRow.BOTTOM, 40f, 20f),
    FULLSCREEN("fullscreen", VideoButtonRow.BOTTOM, 40f, 20f),
    ROTATE("rotate", VideoButtonRow.BOTTOM, 40f, 20f),
    BACKGROUND("background", VideoButtonRow.BOTTOM, 40f, 20f, atEnd = true),
    PIP("pip", VideoButtonRow.BOTTOM, 40f, 20f, atEnd = true),
}

/** The ones that the small player over the page of a video has. */
val CompactVideoButtons =
    setOf(
        VideoButton.BACK,
        VideoButton.CAPTIONS,
        VideoButton.MORE,
        VideoButton.PREVIOUS,
        VideoButton.PLAY,
        VideoButton.NEXT,
        VideoButton.FULLSCREEN,
    )

/** The size of a button that was not changed; the small player has less room. */
fun VideoButton.usualSize(compact: Boolean): Float =
    when {
        !compact -> baseSize
        this == VideoButton.PLAY -> 48f
        this == VideoButton.BACK -> 40f
        else -> baseSize
    }

fun VideoButton.usualIconSize(compact: Boolean): Float = if (compact && this == VideoButton.BACK) 20f else baseIcon

private fun VideoButton.standsAtEnd(compact: Boolean) = atEnd || (compact && this == VideoButton.FULLSCREEN)

/** The middle of a moved button, in thousandths of the screen. */
data class VideoButtonPlace(
    val x: Int,
    val y: Int,
)

data class VideoButtonLook(
    val visible: Boolean = true,
    val sizePercent: Int = 100,
    val opacityPercent: Int = 100,
    /** Which of the icons made for the button; 0 is the usual one. */
    val icon: Int = 0,
    /** Null keeps the button in its row. */
    val place: VideoButtonPlace? = null,
)

val VideoButtonSizes = 60..200
val VideoButtonOpacities = 20..100

/** How the buttons over a video look. Holds only what differs from the usual look, so new buttons and settings come with theirs. */
data class VideoButtonLayout(
    private val changed: Map<VideoButton, VideoButtonLook> = emptyMap(),
) {
    operator fun get(button: VideoButton): VideoButtonLook = changed[button] ?: UsualLook

    fun with(
        button: VideoButton,
        look: VideoButtonLook,
    ) = VideoButtonLayout(if (look == UsualLook) changed - button else changed + (button to look))

    /** Empty for the usual layout. */
    fun save(): String {
        if (changed.isEmpty()) return ""
        return buildJsonObject {
            changed.forEach { (button, look) ->
                put(
                    button.id,
                    buildJsonObject {
                        if (!look.visible) put("visible", false)
                        if (look.sizePercent != UsualLook.sizePercent) put("size", look.sizePercent)
                        if (look.opacityPercent != UsualLook.opacityPercent) put("opacity", look.opacityPercent)
                        if (look.icon != UsualLook.icon) put("icon", look.icon)
                        look.place?.let {
                            put("x", it.x)
                            put("y", it.y)
                        }
                    },
                )
            }
        }.toString()
    }

    companion object {
        private val UsualLook = VideoButtonLook()

        /** Anything that cannot be understood is left at its usual value. */
        fun read(saved: String): VideoButtonLayout {
            if (saved.isBlank()) return VideoButtonLayout()
            val root = runCatching { Json.parseToJsonElement(saved) }.getOrNull() as? JsonObject ?: return VideoButtonLayout()
            return VideoButton.entries.fold(VideoButtonLayout()) { layout, button ->
                val look = (root[button.id] as? JsonObject)?.let(::readLook)
                if (look == null) layout else layout.with(button, look)
            }
        }

        private fun readLook(json: JsonObject): VideoButtonLook {
            val x = json["x"].number()
            val y = json["y"].number()
            return VideoButtonLook(
                visible = (json["visible"] as? JsonPrimitive)?.booleanOrNull ?: UsualLook.visible,
                sizePercent = json["size"].number()?.coerceIn(VideoButtonSizes) ?: UsualLook.sizePercent,
                opacityPercent = json["opacity"].number()?.coerceIn(VideoButtonOpacities) ?: UsualLook.opacityPercent,
                icon = json["icon"].number()?.coerceAtLeast(0) ?: UsualLook.icon,
                place = if (x != null && y != null) VideoButtonPlace(x.coerceIn(0, 1000), y.coerceIn(0, 1000)) else null,
            )
        }

        private fun JsonElement?.number(): Int? = (this as? JsonPrimitive)?.floatOrNull?.takeIf { it.isFinite() }?.roundToInt()
    }
}

/** Distances from the edges of the screen, in dp. */
data class VideoEdges(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
)

/** The screen that the buttons are laid over, in dp. */
data class VideoButtonSpace(
    val width: Float,
    val height: Float,
    /** What the system bars take from the rows. */
    val bars: VideoEdges = VideoEdges(),
    /** What the bars and the cutout take from the buttons that were moved. */
    val safe: VideoEdges = bars,
    /** The seek bar with the time above it. In the small player the time stands in the lower row, above the bar. */
    val seekHeight: Float = 0f,
    /** The small player, where the seek bar lies at the very edge, below the lower row. */
    val compact: Boolean = false,
)

data class VideoButtonBox(
    val left: Float,
    val top: Float,
    val size: Float,
) {
    val centerX get() = left + size / 2
    val centerY get() = top + size / 2
    val right get() = left + size
    val bottom get() = top + size
}

/** Between the rows and the edges of the screen. */
const val VIDEO_ROW_MARGIN = 8f
private const val BOTTOM_ROW_MARGIN = 16f
private const val CENTER_GAP = 20f

private const val COMPACT_ROW_MARGIN = 4f
private const val COMPACT_CENTER_GAP = 28f

/** Left for the title, however large the buttons beside it are. */
private const val LEAST_TITLE = 48f

/** One grid cell of a 16:9 screen is a square. */
const val VIDEO_GRID_COLUMNS = 32
const val VIDEO_GRID_ROWS = 18

private fun VideoButtonLayout.sizeOf(
    button: VideoButton,
    compact: Boolean,
) = button.usualSize(compact) * this[button].sizePercent / 100f

private val VideoButtonSpace.rowMargin get() = if (compact) COMPACT_ROW_MARGIN else VIDEO_ROW_MARGIN
private val VideoButtonSpace.bottomMargin get() = if (compact) COMPACT_ROW_MARGIN else BOTTOM_ROW_MARGIN
private val VideoButtonSpace.centerGap get() = if (compact) COMPACT_CENTER_GAP else CENTER_GAP

private fun VideoButtonLayout.inRow(
    row: VideoButtonRow,
    present: Set<VideoButton>,
) = VideoButton.entries.filter { it.row == row && it in present && this[it].visible && this[it].place == null }

private fun fit(
    available: Float,
    needed: Float,
) = if (needed > available && needed > 0f) (available / needed).coerceAtLeast(0.1f) else 1f

/** Large buttons that do not fit into the width together are all made smaller. */
private fun VideoButtonLayout.rowFit(
    row: VideoButtonRow,
    buttons: List<VideoButton>,
    space: VideoButtonSpace,
): Float {
    val sizes = buttons.sumOf { sizeOf(it, space.compact).toDouble() }.toFloat()
    val gaps = space.centerGap * (buttons.size - 1).coerceAtLeast(0)
    return when (row) {
        VideoButtonRow.TOP -> fit(space.width - space.bars.left - space.bars.right - space.rowMargin * 2 - LEAST_TITLE, sizes)
        VideoButtonRow.CENTER -> fit(space.width - space.rowMargin * 2, sizes + gaps)
        VideoButtonRow.BOTTOM -> fit(space.width - space.bars.left - space.bars.right - space.bottomMargin * 2, sizes)
    }
}

/** How much height the row under the seek bar or the one at the top takes; 0 when nothing stands in it. */
fun VideoButtonLayout.rowHeight(
    row: VideoButtonRow,
    present: Set<VideoButton>,
    space: VideoButtonSpace,
): Float {
    val buttons = inRow(row, present)
    return (buttons.maxOfOrNull { sizeOf(it, space.compact) } ?: 0f) * rowFit(row, buttons, space)
}

/** The height that a row asks for on a screen wide enough for it. */
fun VideoButtonLayout.usualRowHeight(
    row: VideoButtonRow,
    compact: Boolean = false,
): Float = inRow(row, if (compact) CompactVideoButtons else VideoButton.entries.toSet()).maxOfOrNull { sizeOf(it, compact) } ?: 0f

/** Where the seek bar ends: right above the lower row, or at the edge of the small player. */
fun VideoButtonLayout.seekBottom(
    present: Set<VideoButton>,
    space: VideoButtonSpace,
) = if (space.compact) {
    space.height
} else {
    space.height - space.bars.bottom - VIDEO_ROW_MARGIN - rowHeight(VideoButtonRow.BOTTOM, present, space)
}

/** How far to the right the time and the chapter in the lower row of the small player may go. */
fun compactTimeEnd(
    layout: VideoButtonLayout,
    boxes: Map<VideoButton, VideoButtonBox>,
    space: VideoButtonSpace,
): Float {
    val inRow = boxes.filterKeys { it.row == VideoButtonRow.BOTTOM && layout[it].place == null }
    return inRow.values.minOfOrNull { it.left } ?: (space.width - COMPACT_TIME_MARGIN)
}

const val COMPACT_TIME_MARGIN = 12f

/** The height of the seek bar there, until it is measured. */
const val COMPACT_SEEK_HEIGHT = 28f

/** The least height of the lower row there, which the time keeps without buttons. */
const val COMPACT_TIME_HEIGHT = 36f

/** From where to where the title may go between the buttons of the upper row. */
fun VideoButtonLayout.titleSpan(
    present: Set<VideoButton>,
    boxes: Map<VideoButton, VideoButtonBox>,
    space: VideoButtonSpace,
): ClosedFloatingPointRange<Float> {
    val (atEnd, atStart) = inRow(VideoButtonRow.TOP, present).partition { it.atEnd }
    val left = atStart.lastOrNull()?.let { boxes.getValue(it) }?.right ?: (space.bars.left + VIDEO_ROW_MARGIN * 2)
    val right = atEnd.firstOrNull()?.let { boxes.getValue(it) }?.left ?: (space.width - space.bars.right - VIDEO_ROW_MARGIN * 2)
    return left..right.coerceAtLeast(left)
}

/** Where each shown button stands. Those left in the rows close up; the moved ones keep off the edges and the seek bar. */
fun VideoButtonLayout.arrange(
    present: Set<VideoButton>,
    space: VideoButtonSpace,
): Map<VideoButton, VideoButtonBox> {
    val boxes = LinkedHashMap<VideoButton, VideoButtonBox>()
    val seekBottom = seekBottom(present, space)
    VideoButtonRow.entries.forEach { row ->
        val buttons = inRow(row, present)
        val fit = rowFit(row, buttons, space)
        val middle =
            when (row) {
                VideoButtonRow.TOP -> space.bars.top + space.rowMargin + rowHeight(row, present, space) / 2
                VideoButtonRow.CENTER -> space.height / 2
                VideoButtonRow.BOTTOM if space.compact -> seekBottom - space.seekHeight - rowHeight(row, present, space) / 2
                VideoButtonRow.BOTTOM -> seekBottom + rowHeight(row, present, space) / 2
            }

        fun place(
            from: Float,
            group: List<VideoButton>,
            gap: Float = 0f,
        ) {
            var left = from
            group.forEach { button ->
                val size = sizeOf(button, space.compact) * fit
                boxes[button] = VideoButtonBox(left, middle - size / 2, size)
                left += size + gap * fit
            }
        }
        if (row == VideoButtonRow.CENTER) {
            val width = (buttons.sumOf { sizeOf(it, space.compact).toDouble() }.toFloat() + space.centerGap * (buttons.size - 1)) * fit
            place((space.width - width) / 2, buttons, space.centerGap)
        } else {
            val margin = if (row == VideoButtonRow.TOP) space.rowMargin else space.bottomMargin
            val (atEnd, atStart) = buttons.partition { it.standsAtEnd(space.compact) }
            place(space.bars.left + margin, atStart)
            val width = atEnd.sumOf { sizeOf(it, space.compact).toDouble() }.toFloat() * fit
            place(space.width - space.bars.right - margin - width, atEnd)
        }
    }
    VideoButton.entries.forEach { button ->
        val place = this[button].place ?: return@forEach
        if (button in present && this[button].visible) {
            boxes[button] = movedBox(place, sizeOf(button, space.compact), space, seekBottom - space.seekHeight, seekBottom)
        }
    }
    return boxes
}

private fun movedBox(
    place: VideoButtonPlace,
    size: Float,
    space: VideoButtonSpace,
    seekTop: Float,
    seekBottom: Float,
): VideoButtonBox {
    fun inside(
        middle: Float,
        start: Float,
        end: Float,
    ) = (middle - size / 2).coerceAtMost(end - size).coerceAtLeast(start)

    val left = inside(space.width * place.x / 1000f, space.safe.left, space.width - space.safe.right)
    val top = inside(space.height * place.y / 1000f, space.safe.top, space.height - space.safe.bottom)
    if (seekTop >= seekBottom || top >= seekBottom || top + size <= seekTop) return VideoButtonBox(left, top, size)
    val fitsBelow = seekBottom + size <= space.height - space.safe.bottom
    val below = fitsBelow && top + size / 2 > (seekTop + seekBottom) / 2
    return VideoButtonBox(left, if (below) seekBottom else (seekTop - size).coerceAtLeast(space.safe.top), size)
}

/** The button under a finger, or the nearest one within [reach]. */
fun Map<VideoButton, VideoButtonBox>.buttonAt(
    x: Float,
    y: Float,
    reach: Float,
): VideoButton? =
    entries
        .filter { (_, box) -> x in box.left - reach..box.right + reach && y in box.top - reach..box.bottom + reach }
        .minByOrNull { (_, box) -> hypot(x - box.centerX, y - box.centerY) }
        ?.key

/** The place nearest to a point in dp, on the grid; null when the point is as good as [home], where the button stands by itself. */
fun snappedPlace(
    x: Float,
    y: Float,
    space: VideoButtonSpace,
    home: VideoButtonBox?,
): VideoButtonPlace? {
    val cellX = space.width / VIDEO_GRID_COLUMNS
    val cellY = space.height / VIDEO_GRID_ROWS
    if (home != null && abs(x - home.centerX) < cellX * 0.7f && abs(y - home.centerY) < cellY * 0.7f) return null
    return VideoButtonPlace(
        gridLine((x / cellX).roundToInt(), VIDEO_GRID_COLUMNS),
        gridLine((y / cellY).roundToInt(), VIDEO_GRID_ROWS),
    )
}

/** One grid line further from where the button stands now. */
fun nudgedPlace(
    box: VideoButtonBox,
    columns: Int,
    rows: Int,
    space: VideoButtonSpace,
): VideoButtonPlace {
    fun moved(
        middle: Float,
        steps: Int,
        length: Float,
        lines: Int,
    ): Int {
        if (steps == 0) return (middle / length * 1000).roundToInt().coerceIn(0, 1000)
        val now = middle / length * lines
        // From between two lines the first step goes to the next line, not over it.
        val line = if (steps > 0) floor(now + 0.05f).toInt() + steps else -floor(-now + 0.05f).toInt() + steps
        return gridLine(line, lines)
    }
    return VideoButtonPlace(
        moved(box.centerX, columns, space.width, VIDEO_GRID_COLUMNS),
        moved(box.centerY, rows, space.height, VIDEO_GRID_ROWS),
    )
}

private fun gridLine(
    line: Int,
    lines: Int,
) = (line * 1000f / lines).roundToInt().coerceIn(0, 1000)

/** Whether a finger that starts here may change brightness or volume: the zones lie at both sides, in the middle of the height. */
fun inVideoLevelZone(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    widthPercent: Int,
    heightPercent: Int,
): Boolean {
    val zone = width * widthPercent / 100f
    val margin = height * (100 - heightPercent) / 200f
    return (x <= zone || x >= width - zone) && y >= margin && y <= height - margin
}

val VideoLevelZoneWidths = 10..50
val VideoLevelZoneHeights = 30..100

/** How far a double tap at the side of a short goes. */
const val SHORTS_SEEK_SECONDS = 5
