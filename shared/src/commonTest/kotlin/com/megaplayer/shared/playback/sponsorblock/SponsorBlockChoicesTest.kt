package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.settings.PortableSetting
import com.megaplayer.shared.settings.PortableSettings
import com.megaplayer.shared.settings.SettingType
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SponsorBlockChoicesTest {
    @Test
    fun savedActionsAreReadAndWrongOnesIgnored() {
        val read = sponsorBlockBehaviors("filler:ONCE,sponsor:NOPE,old:ALWAYS,poi_highlight:ALWAYS")
        assertEquals(SponsorBlockBehavior.ONCE, read["filler"])
        assertEquals(SponsorBlockBehavior.ALWAYS, read["sponsor"])
        assertEquals(SponsorBlockBehavior.MARK, read[SPONSOR_BLOCK_HIGHLIGHT])
        assertEquals(sponsorBlockKindIds.toSet(), read.keys)
        assertEquals(read, sponsorBlockBehaviors(saveSponsorBlockBehaviors(read)))
    }

    @Test
    fun onlyChangedColorsAreKept() {
        val saved = withSponsorBlockColor("", "sponsor", 0x00000A)
        assertEquals("sponsor:00000A", saved)
        assertEquals(0x00000A, sponsorBlockColors(saved)["sponsor"])
        assertEquals("", withSponsorBlockColor(saved, "sponsor", null))
        assertNull(parseHexColor("#12345"))
        assertNull(parseHexColor("-12345"))
    }

    @Test
    fun theSharedActionMovesToEveryChosenKindOnce() {
        val backing = MapSettings("sponsorBlockCategories" to "sponsor,intro", "sponsorBlockAction" to 1)
        val settings = Settings(backing)
        assertMoved(settings)
        assertFalse(backing.hasKey("sponsorBlockCategories"))
        assertFalse(backing.hasKey("sponsorBlockAction"))

        settings.sponsorBlockActions = saveSponsorBlockBehaviors(mapOf("intro" to SponsorBlockBehavior.OFF))
        assertEquals(SponsorBlockBehavior.OFF, sponsorBlockBehaviors(Settings(backing).sponsorBlockActions)["intro"])
    }

    @Test
    fun theSharedActionOfAnOldBackupMovesToo() {
        val settings = Settings(MapSettings())
        settings.importBackupSettings(
            PortableSettings(
                entries =
                    listOf(
                        PortableSetting("sponsorBlockCategories", SettingType.STRING, "sponsor,intro"),
                        PortableSetting("sponsorBlockAction", SettingType.INT, "1"),
                    ),
            ),
        )
        assertMoved(settings)
    }

    private fun assertMoved(settings: Settings) {
        val behaviors = sponsorBlockBehaviors(settings.sponsorBlockActions)
        assertEquals(SponsorBlockBehavior.BUTTON, behaviors["sponsor"])
        assertEquals(SponsorBlockBehavior.BUTTON, behaviors["intro"])
        assertEquals(SponsorBlockBehavior.OFF, behaviors["selfpromo"])
        assertEquals("sponsor,intro", settings.sponsorBlockPodcastCategories)
    }

    @Test
    fun onlySafeServersAreAccepted() {
        assertEquals("https://example.org/sb", normalizeSponsorBlockServer(" https://example.org/sb/ "))
        listOf("http://example.org", "example.org", "https://", "https://localhost", "https://a@example.org", "https://example.org?x=1")
            .forEach { assertNull(normalizeSponsorBlockServer(it), it) }
    }

    @Test
    fun settingsReturnFromTheirText() {
        val settings =
            Settings(MapSettings()).apply {
                sponsorBlockActions =
                    saveSponsorBlockBehaviors(mapOf("intro" to SponsorBlockBehavior.BUTTON, "sponsor" to SponsorBlockBehavior.OFF))
                sponsorBlockColors = withSponsorBlockColor("", "intro", 0x123456)
                sponsorBlockShortestSeconds = 3
                sponsorBlockUndoSeconds = 0
                sponsorBlockShowRealLength = true
                sponsorBlockServer = "https://example.org"
                sponsorBlockUserId = "a".repeat(40)
            }
        val text = exportSponsorBlockConfig(settings)
        assertFalse("a".repeat(40) in text)
        val other = Settings(MapSettings()).apply { applySponsorBlockConfig(requireNotNull(parseSponsorBlockConfig(text))) }
        assertEquals(settings.sponsorBlockActions, other.sponsorBlockActions)
        assertEquals(settings.sponsorBlockColors, other.sponsorBlockColors)
        assertEquals(3, other.sponsorBlockShortestSeconds)
        assertEquals(0, other.sponsorBlockUndoSeconds)
        assertTrue(other.sponsorBlockShowRealLength)
        assertEquals("https://example.org", other.sponsorBlockServer)
        assertEquals("", other.sponsorBlockUserId)

        assertEquals("a".repeat(40), parseSponsorBlockConfig(exportSponsorBlockConfig(settings, withUserId = true))?.userId)
    }

    @Test
    fun aForeignTextIsNotTakenForSettings() {
        listOf("", "{", "[]", "{}", """{"serverAddress":"http://example.org"}""").forEach { assertNull(parseSponsorBlockConfig(it), it) }
    }
}
