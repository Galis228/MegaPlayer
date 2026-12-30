package com.megaplayer.android.video

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The seconds before the next video starts by itself. Only one count runs at a time, and it ends with [scope]. */
internal class VideoCountdown(
    private val scope: CoroutineScope,
    private val onFinished: () -> Unit,
) {
    data class Left(
        val seconds: Int,
        val total: Int,
    )

    /** Null while nothing is counted. */
    var left by mutableStateOf<Left?>(null)
        private set

    private var job: Job? = null

    fun start(seconds: Int) {
        job?.cancel()
        left = Left(seconds, seconds)
        job =
            scope.launch {
                for (second in seconds - 1 downTo 0) {
                    delay(1_000)
                    left = Left(second, seconds)
                }
                left = null
                onFinished()
            }
    }

    fun cancel() {
        job?.cancel()
        job = null
        left = null
    }
}

/** What follows the end of a video. */
internal enum class VideoEnd {
    /** The player goes on by itself, without a gap. */
    GO_ON,
    COUNT_DOWN,
    STOP,
}

/** [seen] tells whether the picture is on the screen: a count nobody can see or cancel only makes a pause. */
internal fun videoEnd(
    sleeps: Boolean,
    autoplay: Boolean,
    repeatMode: Int,
    hasNext: Boolean,
    seen: Boolean,
    countdownSeconds: Int,
): VideoEnd =
    when {
        sleeps -> VideoEnd.STOP
        repeatMode == Player.REPEAT_MODE_ONE -> VideoEnd.GO_ON
        !autoplay && repeatMode == Player.REPEAT_MODE_OFF -> VideoEnd.STOP
        hasNext && seen && countdownSeconds > 0 -> VideoEnd.COUNT_DOWN
        else -> VideoEnd.GO_ON
    }
