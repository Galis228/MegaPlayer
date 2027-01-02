package com.megaplayer.android.youtube

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The answers follow the layouts known from open clients of YouTube; they are not copies of real pages. */
class YouTubeBellTest {
    @Test
    fun olderMenuGivesChoicesAndTheCurrentOne() {
        val bell =
            YouTubeParser.bell(
                json(
                    """{"button":{"subscriptionNotificationToggleButtonRenderer":{"currentStateId":2,"states":[
                    {"stateId":3,"state":{"buttonRenderer":{"icon":{"iconType":"NOTIFICATIONS_NONE"}}}},
                    {"stateId":2,"state":{"buttonRenderer":{"icon":{"iconType":"NOTIFICATIONS_ACTIVE"}}}}],
                    "command":{"items":[${menuItem(ALL)},${menuItem(PERSONALIZED)},${menuItem(OFF)}]}}}}""",
                ),
                CHANNEL,
            )

        assertEquals(YouTubeBellLevel.All, bell?.current)
        assertEquals(
            mapOf(
                YouTubeBellLevel.All to ALL,
                YouTubeBellLevel.Personalized to PERSONALIZED,
                YouTubeBellLevel.Off to OFF,
            ),
            bell?.commands,
        )
    }

    @Test
    fun newerSheetGivesTheSelectedChoice() {
        val bell = YouTubeParser.bell(json("""{"sheet":[${sheetItem(ALL, false)},${sheetItem(OFF, true)}]}"""), CHANNEL)

        assertEquals(YouTubeBellLevel.Off, bell?.current)
        assertEquals(setOf(YouTubeBellLevel.All, YouTubeBellLevel.Off), bell?.commands?.keys)
    }

    @Test
    fun unreadableCommandIsKnownByItsIcon() {
        val item =
            """{"menuServiceItemRenderer":{"icon":{"iconType":"NOTIFICATIONS_OFF"},"serviceEndpoint":
            {"modifyChannelNotificationPreferenceEndpoint":{"params":"?"}}}}"""

        assertEquals(YouTubeBell(null, mapOf(YouTubeBellLevel.Off to "?")), YouTubeParser.bell(json("""{"items":[$item]}"""), CHANNEL))
    }

    @Test
    fun withoutChoicesOrWithThoseOfAnotherChannelThereIsNoBell() {
        assertNull(YouTubeParser.bell(JsonObject(emptyMap()), CHANNEL))
        assertNull(YouTubeParser.bell(json("""{"items":[${menuItem(ALL)}]}"""), "UCaaaaaaaaaaaaaaaaaaaaaa"))
    }

    private fun menuItem(params: String) =
        """{"menuServiceItemRenderer":{"serviceEndpoint":{"modifyChannelNotificationPreferenceEndpoint":{"params":"$params"}}}}"""

    private fun sheetItem(
        params: String,
        selected: Boolean,
    ) = """{"listItemViewModel":{"isSelected":$selected,"rendererContext":{"commandContext":{"onTap":{"innertubeCommand":
        {"modifyChannelNotificationPreferenceEndpoint":{"params":"$params"}}}}}}}"""

    private fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

    private companion object {
        const val CHANNEL = "UCabcdefghijklmnopqrstuv"
        const val ALL = "ChhVQ2FiY2RlZmdoaWprbG1ub3BxcnN0dXYSAggCGAA%3D"
        const val PERSONALIZED = "ChhVQ2FiY2RlZmdoaWprbG1ub3BxcnN0dXYSAggBGAA%3D"
        const val OFF = "ChhVQ2FiY2RlZmdoaWprbG1ub3BxcnN0dXYSAggDGAA%3D"
    }
}
