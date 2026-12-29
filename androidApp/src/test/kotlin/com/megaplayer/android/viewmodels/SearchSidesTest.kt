package com.megaplayer.android.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchSidesTest {
    private val sides = SearchSides()

    @Test
    fun theOtherSideIsSearchedOnlyWhenOpenedAndOnlyOnce() {
        sides.open(SearchSide.Music)
        sides.submit("кино")
        assertEquals("кино", sides.takeQuery())
        assertNull(sides.takeQuery())

        sides.choose(SearchSide.Video)
        assertEquals("кино", sides.takeQuery())
        sides.choose(SearchSide.Music)
        assertNull(sides.takeQuery())
        sides.choose(SearchSide.Video)
        assertNull(sides.takeQuery())
    }

    @Test
    fun songsAreSearchedAgainAfterTheTextWasChangedOnTheVideoSide() {
        sides.open(SearchSide.Video)
        sides.submit("кино")
        sides.takeQuery()
        sides.choose(SearchSide.Music)
        sides.takeQuery()
        sides.choose(SearchSide.Video)

        sides.edit()
        assertNull(sides.takeQuery())
        sides.submit("кино")
        assertEquals("кино", sides.takeQuery())

        sides.choose(SearchSide.Music)
        assertEquals("кино", sides.takeQuery())
    }

    @Test
    fun startsOnTheSideOfThePartItWasOpenedFrom() {
        sides.open(SearchSide.Video)
        assertEquals(SearchSide.Video, sides.side)

        // Back from a page of the results: the chosen side stays.
        sides.submit("кино")
        sides.choose(SearchSide.Music)
        sides.leave()
        sides.open(SearchSide.Video)
        assertEquals(SearchSide.Music, sides.side)

        // Left and opened anew.
        sides.close()
        sides.leave()
        sides.open(SearchSide.Video)
        assertEquals(SearchSide.Video, sides.side)

        sides.open(SearchSide.Music)
        assertEquals(SearchSide.Music, sides.side)
    }

    @Test
    fun linkReplacedByASongNameIsSearchedForAsThatName() {
        sides.submit("https://open.spotify.com/track/1")
        sides.takeQuery()

        sides.replaced("Кино Группа крови")

        assertNull(sides.takeQuery())
        sides.choose(SearchSide.Video)
        assertEquals("Кино Группа крови", sides.takeQuery())
    }
}
