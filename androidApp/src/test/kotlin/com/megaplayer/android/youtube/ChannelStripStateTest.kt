package com.megaplayer.android.youtube

import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.megaplayer.android.ui.component.AppHeaderState
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelStripStateTest {
    private val header =
        AppHeaderState().apply {
            limit = 56f
            canHide = true
        }
    private val strip = ChannelStripState(header).apply { height = 100f }

    /** Moves the list as a finger does; the strip hears of it before the header, which is further out. */
    private fun scroll(y: Float) {
        strip.connection.onPostScroll(Offset(0f, y), Offset.Zero, NestedScrollSource.UserInput)
        header.connection.onPostScroll(Offset(0f, y), Offset.Zero, NestedScrollSource.UserInput)
    }

    private fun letGo() =
        runBlocking {
            val clock = BroadcastFrameClock()
            val settling =
                async(clock) {
                    strip.connection.onPostFling(Velocity.Zero, Velocity.Zero)
                    header.connection.onPostFling(Velocity.Zero, Velocity.Zero)
                }
            var time = 0L
            while (!settling.isCompleted) {
                yield()
                clock.sendFrame(time)
                time += 16_000_000L
            }
        }

    @Test
    fun comesBackFarFromTheStart() {
        scroll(-30f)
        assertEquals("It leaves together with the list", 30f, strip.shift, 0f)
        scroll(-5_000f)
        assertEquals(156f, strip.shift, 0f)
        // The header's own line first, then the channels under it.
        scroll(56f)
        assertEquals(0f, header.hidden, 0f)
        assertEquals(100f, strip.shift, 0f)
        scroll(100f)
        assertEquals(0f, strip.shift, 0f)
    }

    @Test
    fun settlesWholeAndWithoutAGap() {
        scroll(-5_000f)
        scroll(130f)
        letGo()
        assertEquals(0f, strip.shift, 0.5f)
        scroll(-40f)
        letGo()
        assertTrue(strip.shift >= header.hidden)
    }

    @Test
    fun staysNearTheStartOfTheList() {
        scroll(-120f)
        letGo()
        assertEquals(header.hidden, strip.shift, 0.5f)
    }
}
