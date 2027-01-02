package com.megaplayer.android.youtube

import com.megaplayer.shared.youtube.playback.PlaybackResource
import kotlin.math.roundToInt

private val QUALITY_STEPS = listOf(144, 240, 360, 480, 720, 1080, 1440, 2160, 4320)

/** Heights that a picture of an unknown width most often has when it is a tall 9:16 one. */
private val TALL_HEIGHTS = mapOf(256 to 144, 426 to 240, 854 to 480, 1280 to 720, 1920 to 1080, 2560 to 1440, 3840 to 2160)

/** Encoders round the sides, so a picture may be a little larger than its frame. */
private const val FRAME_TOLERANCE = 0.95f

/**
 * The quality as YouTube names it: the 16:9 frame, lying or standing, that the picture fits into. A wide 1280x640 and a
 * tall 720x1280 are both 720.
 */
fun qualityStep(
    height: Int,
    width: Int? = null,
): Int {
    if (width == null || width <= 0) TALL_HEIGHTS[height]?.let { return it }
    val frame = if (width == null || width <= 0) height else maxOf(minOf(width, height), (maxOf(width, height) * 9f / 16).roundToInt())
    return QUALITY_STEPS.firstOrNull { it >= frame * FRAME_TOLERANCE } ?: QUALITY_STEPS.last()
}

/** The height of a 9:16 picture of the quality [step]. */
internal fun tallHeight(step: Int): Int = (step * 16 + 8) / 9

/** The pictures of one video by their quality. Only the played one has to have a [width], the others are of the same shape. */
internal class PictureSizes(
    heights: List<Int>,
    private val width: Int? = null,
    private val height: Int? = null,
    private val widths: Map<Int, Int> = emptyMap(),
) {
    private val byStep: Map<Int, Int> =
        (heights + listOfNotNull(height)).filter { it > 0 }.sorted().associateBy(::stepOf)

    /** The qualities to choose from, the best one first. */
    val steps: List<Int> = byStep.keys.sortedDescending()
    val current: Int? = height?.let(::stepOf)
    val isTall: Boolean = width != null && height != null && height > width

    /** The height of the best picture within the quality [limit], or of the smallest one. */
    fun heightWithin(limit: Int): Int? = byStep[steps.firstOrNull { it <= limit } ?: steps.lastOrNull()]

    fun stepOf(pictureHeight: Int): Int {
        val shown = widths[pictureHeight] ?: if (width != null && height != null && height > 0) pictureHeight * width / height else null
        return qualityStep(pictureHeight, shown)
    }
}

internal fun PlaybackResource.pictureSizes(): PictureSizes =
    PictureSizes(
        heights = availableVideoHeights,
        width = videoWidth,
        height = videoHeight,
        widths =
            sabrVideoBootstrap
                ?.videoVariants
                .orEmpty()
                .mapNotNull { variant -> variant.width?.let { variant.height to it } }
                .toMap(),
    )
