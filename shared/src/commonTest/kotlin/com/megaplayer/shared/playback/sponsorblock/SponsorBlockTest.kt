package com.megaplayer.shared.playback.sponsorblock

import kotlin.test.Test
import kotlin.test.assertEquals

class SponsorBlockTest {
    @Test
    fun keepsWhatWasChosenAndMergesWhatTouches() {
        val parts =
            listOf(
                SponsorBlockPart(0L..5_000L, "intro"),
                SponsorBlockPart(4_000L..9_000L, "sponsor"),
                SponsorBlockPart(20_000L..30_000L, "selfpromo"),
                SponsorBlockPart(22_000L..25_000L, "sponsor"),
            )
        assertEquals(listOf(4_000L..9_000L, 20_000L..30_000L), parts.toSkip(setOf("sponsor", "selfpromo")))
        assertEquals(listOf(0L..9_000L, 22_000L..25_000L), parts.toSkip(setOf("sponsor", "intro")))
        assertEquals(emptyList(), parts.toSkip(emptySet()))
    }

    @Test
    fun ignoresUnknownCategories() {
        assertEquals(setOf("sponsor", "filler"), chosenSponsorBlockCategories("sponsor,old,filler"))
        assertEquals(emptySet(), chosenSponsorBlockCategories(""))
    }
}
