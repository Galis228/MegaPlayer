package com.megaplayer.android.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class MiniPlayerInsetsTest {
    @Test
    fun `without a navigation bar the player keeps off the edge and the system buttons`() {
        assertEquals(8.dp, miniPlayerBottomGap(systemBottomInset = 0.dp, margin = 8.dp))
        assertEquals(24.dp, miniPlayerBottomGap(systemBottomInset = 24.dp, margin = 8.dp))
        assertEquals(56.dp, miniPlayerBottomGap(systemBottomInset = 48.dp, margin = 8.dp))
    }

    @Test
    fun `the end of a list is above the player`() {
        val insets =
            calculateMiniPlayerInsets(
                systemBottomInset = 24.dp,
                navigationBottomInset = 104.dp,
                navigationConsumesSpace = true,
                playerHeight = 64.dp,
                navigationSpacing = 8.dp,
            )
        assertEquals(112.dp, insets.bottomOffset)
        assertEquals(72.dp, insets.contentBottomInset)
    }
}
