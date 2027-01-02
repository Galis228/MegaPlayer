package com.megaplayer.shared.settings

import com.megaplayer.shared.settings.MiniPlayerButton.CLOSE
import com.megaplayer.shared.settings.MiniPlayerButton.NEXT
import com.megaplayer.shared.settings.MiniPlayerButton.PLAY
import com.megaplayer.shared.settings.MiniPlayerButton.PREVIOUS
import com.megaplayer.shared.settings.MiniPlayerButton.WINDOW
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class MiniPlayerLookTest {
    @Test
    fun aSavedOrderKeepsItsPlacesAndTakesInTheButtonsItDoesNotName() {
        assertEquals(VideoMiniButtons, miniButtonOrder("", VideoMiniButtons))
        assertEquals(VideoMiniButtons, miniButtonOrder("GONE", VideoMiniButtons))
        assertEquals(
            listOf(CLOSE, PLAY, NEXT, WINDOW, PREVIOUS),
            miniButtonOrder("CLOSE,PLAY,CLOSE,NEXT,WINDOW,PREVIOUS,GONE", VideoMiniButtons),
        )
        assertEquals(listOf(PREVIOUS, CLOSE, PLAY, NEXT, WINDOW), miniButtonOrder("CLOSE,PLAY", VideoMiniButtons))
    }

    @Test
    fun aNarrowPlayerKeepsTheImportantButtonsInTheirOrder() {
        val buttons = listOf(PREVIOUS, PLAY, NEXT, CLOSE)
        assertEquals(buttons, miniButtonsThatFit(buttons, widthDp = 264f))
        assertEquals(listOf(PLAY, CLOSE), miniButtonsThatFit(buttons, widthDp = 168f))
        assertEquals(listOf(PLAY), miniButtonsThatFit(buttons, widthDp = 40f))
    }

    @Test
    fun aButtonOfTheVideoIsShownInItsPlaceAndHidden() {
        val settings = Settings(MapSettings())
        assertEquals(listOf(PLAY, CLOSE), settings.videoMiniLook().buttons)
        settings.showVideoMiniButton(NEXT, true)
        assertEquals(listOf(PLAY, NEXT, CLOSE), settings.videoMiniLook().buttons)
        settings.showVideoMiniButton(PLAY, false)
        assertEquals(listOf(NEXT, CLOSE), settings.videoMiniLook().buttons)
    }

    @Test
    fun cornersAreNeverRounderThanHalfOfThePlayer() {
        val settings = Settings(MapSettings())
        settings.videoMiniHeightDp = 56
        settings.videoMiniCornerDp = 40
        assertEquals(28, settings.videoMiniLook().cornerDp)
    }
}
