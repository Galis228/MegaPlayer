package com.megaplayer.android.video

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VideoSheetSettleTest {
    private class Frames(
        private val scope: TestScope,
    ) : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            delay(16)
            return onFrame(scope.testScheduler.currentTime * 1_000_000)
        }
    }

    private class Speed(
        override val scaleFactor: Float,
    ) : MotionDurationScale

    private fun settles(
        from: Float,
        to: Float,
        held: Boolean = false,
        interruptedAt: Float? = null,
        durationScale: Float = 1f,
        end: (Float) -> Unit,
    ) = runTest {
        val progress = Animatable(from)
        launch(Frames(this) + Speed(durationScale)) { progress.settleTo(to, velocity = 0f) { held } }
        if (interruptedAt != null) {
            advanceTimeBy(80)
            assertTrue(progress.isRunning)
            launch { progress.snapTo(interruptedAt) }
        }
        advanceUntilIdle()
        end(progress.value)
    }

    @Test
    fun interruptedExpansionStillOpensFully() = settles(from = 0f, to = 1f, interruptedAt = 0.5f) { assertEquals(1f, it) }

    @Test
    fun interruptedCollapseStillClosesFully() = settles(from = 1f, to = 0f, interruptedAt = 0.5f) { assertEquals(0f, it) }

    @Test
    fun aFingerThatHoldsTheSheetKeepsIt() = settles(from = 0f, to = 1f, held = true, interruptedAt = 0.5f) { assertEquals(0.5f, it) }

    @Test
    fun withoutAnimationsTheSheetReachesItsEnd() = settles(from = 0f, to = 1f, durationScale = 0f) { assertEquals(1f, it) }
}
