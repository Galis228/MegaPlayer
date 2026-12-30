package com.megaplayer.android.ui

import com.megaplayer.android.youtube.AppSection
import com.megaplayer.shared.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NavigationSwipeTest {
    private fun target(
        section: AppSection,
        tab: Screen,
        forward: Boolean,
        tabs: Boolean = true,
        sections: Boolean = true,
        hideShorts: Boolean = false,
        startTab: Screen = Screen.Home,
    ) = swipeTarget(
        section = section,
        tab = tab,
        forward = forward,
        betweenTabs = tabs,
        betweenSections = sections,
        sections = if (hideShorts) AppSection.entries - AppSection.Shorts else AppSection.entries,
        startTab = { if (it == AppSection.YouTube) startTab else Screen.Home },
    )

    @Test
    fun tabsComeBeforeSections() {
        assertEquals(SwipeTarget(AppSection.Music, Screen.Library), target(AppSection.Music, Screen.Home, true))
        assertEquals(SwipeTarget(AppSection.YouTube, Screen.Home), target(AppSection.Music, Screen.YouTubeYou, true))
        assertEquals(SwipeTarget(AppSection.Music, Screen.YouTubeYou), target(AppSection.YouTube, Screen.Home, false))
    }

    @Test
    fun onlyTabs_stopAtTheEdge() {
        assertNull(target(AppSection.Music, Screen.YouTubeYou, true, sections = false))
        assertNull(target(AppSection.Music, Screen.Home, false, sections = false))
        assertNull(target(AppSection.Shorts, Screen.Home, false, sections = false))
    }

    @Test
    fun onlySections_openTheirFirstTab() {
        assertEquals(SwipeTarget(AppSection.YouTube, Screen.Home), target(AppSection.Music, Screen.Library, true, tabs = false))
        assertEquals(SwipeTarget(AppSection.Shorts, Screen.Home), target(AppSection.YouTube, Screen.Home, true, tabs = false))
        assertEquals(SwipeTarget(AppSection.YouTube, Screen.Home), target(AppSection.Shorts, Screen.Home, false, tabs = false))
    }

    @Test
    fun onlySections_openTheTabChosenForThem() {
        assertEquals(
            SwipeTarget(AppSection.YouTube, Screen.YouTubeSubscriptions),
            target(AppSection.Music, Screen.Home, true, tabs = false, startTab = Screen.YouTubeSubscriptions),
        )
    }

    @Test
    fun hiddenShorts_areSkipped() {
        assertNull(target(AppSection.YouTube, Screen.YouTubeYou, true, hideShorts = true))
    }
}
