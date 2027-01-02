package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import io.ktor.http.URLParserException
import io.ktor.http.URLProtocol
import io.ktor.http.Url

/** Everything viewers mark that can be skipped, in the order the settings show it. */
val sponsorBlockCategoryIds =
    listOf("sponsor", "selfpromo", "interaction", "intro", "outro", "preview", "hook", "filler", "music_offtopic")

/** The moment a video is watched for: a point to go to, not a part to skip. */
const val SPONSOR_BLOCK_HIGHLIGHT = "poi_highlight"

/** All kinds of marks. */
val sponsorBlockKindIds = sponsorBlockCategoryIds + SPONSOR_BLOCK_HIGHLIGHT

const val SPONSOR_BLOCK_SERVER = "https://sponsor.ajay.app"
const val MAX_SPONSOR_BLOCK_NOTICE_SECONDS = 10
const val MAX_SPONSOR_BLOCK_SHORTEST_SECONDS = 30

private val usualBehaviors =
    sponsorBlockKindIds.associateWith {
        when (it) {
            "sponsor", "selfpromo", "interaction" -> SponsorBlockBehavior.ALWAYS
            SPONSOR_BLOCK_HIGHLIGHT -> SponsorBlockBehavior.MARK
            else -> SponsorBlockBehavior.OFF
        }
    }

private val usualColors =
    mapOf(
        "sponsor" to 0x1FC46A,
        "selfpromo" to 0xE8D33C,
        "interaction" to 0xD56BFF,
        "intro" to 0x00C9D6,
        "outro" to 0x5560FF,
        "preview" to 0x3C8CFF,
        "hook" to 0x7F8FE8,
        "filler" to 0x8A6CFF,
        "music_offtopic" to 0xFF9A3C,
        SPONSOR_BLOCK_HIGHLIGHT to 0xFF1684,
    )

/** What can be done with marks of [category]. A single moment is not skipped, only gone to. */
fun sponsorBlockBehaviorsFor(category: String): List<SponsorBlockBehavior> =
    if (category == SPONSOR_BLOCK_HIGHLIGHT) {
        listOf(SponsorBlockBehavior.BUTTON, SponsorBlockBehavior.MARK, SponsorBlockBehavior.OFF)
    } else {
        SponsorBlockBehavior.entries
    }

private fun savedPairs(saved: String): Map<String, String> =
    saved
        .split(',')
        .mapNotNull { entry -> entry.split(':').takeIf { it.size == 2 && it[0] in sponsorBlockKindIds }?.let { it[0] to it[1] } }
        .toMap()

/** What to do with every kind of marks in videos. */
fun sponsorBlockBehaviors(saved: String = Settings.shared.sponsorBlockActions): Map<String, SponsorBlockBehavior> {
    val pairs = savedPairs(saved)
    return usualBehaviors.mapValues { (category, usual) ->
        sponsorBlockBehaviorsFor(category).firstOrNull { it.name == pairs[category] } ?: usual
    }
}

fun saveSponsorBlockBehaviors(behaviors: Map<String, SponsorBlockBehavior>): String =
    sponsorBlockBehaviors("").plus(behaviors).entries.joinToString(",") { (category, behavior) -> "$category:${behavior.name}" }

/** Colors of all kinds as 0xRRGGBB. */
fun sponsorBlockColors(saved: String = Settings.shared.sponsorBlockColors): Map<String, Int> {
    val pairs = savedPairs(saved)
    return usualColors.mapValues { (category, usual) -> pairs[category]?.let(::parseHexColor) ?: usual }
}

/** Null puts the usual color of [category] back. */
fun withSponsorBlockColor(
    saved: String,
    category: String,
    rgb: Int?,
): String =
    sponsorBlockColors(saved)
        .plus(category to (rgb ?: usualColors.getValue(category)))
        .filter { (kind, color) -> color != usualColors[kind] }
        .entries
        .joinToString(",") { (kind, color) -> "$kind:${hexColor(color)}" }

fun hexColor(rgb: Int): String =
    (rgb and 0xFFFFFF)
        .toString(16)
        .padStart(6, '0')
        .uppercase()

fun parseHexColor(text: String): Int? {
    val digits = text.trim().removePrefix("#")
    if (digits.length != 6 || digits.any { it.digitToIntOrNull(16) == null }) return null
    return digits.toInt(16)
}

/** What podcasts skip. They have no picture, so there is nothing to choose but yes or no. */
fun chosenSponsorBlockCategories(saved: String = Settings.shared.sponsorBlockPodcastCategories): Set<String> =
    saved.split(',').filterTo(linkedSetOf()) { it in sponsorBlockCategoryIds }

/** The settings of the versions where all kinds shared one action, stored by its number: by itself, with a button, only mark. */
internal fun convertSharedSponsorBlockAction(
    categories: String?,
    action: Int?,
): String {
    val chosen = chosenSponsorBlockCategories(categories ?: "sponsor,selfpromo,interaction")
    val behavior =
        when (action) {
            1 -> SponsorBlockBehavior.BUTTON
            2 -> SponsorBlockBehavior.MARK
            else -> SponsorBlockBehavior.ALWAYS
        }
    return saveSponsorBlockBehaviors(
        sponsorBlockCategoryIds.associateWith { if (it in chosen) behavior else SponsorBlockBehavior.OFF },
    )
}

/** The address of a server as it is used, or null when it is not a safe one. */
fun normalizeSponsorBlockServer(text: String): String? {
    val address = text.trim().trimEnd('/')
    if (address.any { it.isWhitespace() || it == '\\' } || !address.startsWith("https://", ignoreCase = true)) return null
    val url =
        try {
            Url(address)
        } catch (_: URLParserException) {
            return null
        } catch (_: IllegalArgumentException) {
            return null
        }
    if (url.protocol != URLProtocol.HTTPS || url.host.isBlank() || '.' !in url.host) return null
    if (url.user != null || url.password != null || '?' in address || '#' in address || '@' in address) return null
    return address
}

fun sponsorBlockServer(settings: Settings = Settings.shared): String =
    normalizeSponsorBlockServer(settings.sponsorBlockServer) ?: SPONSOR_BLOCK_SERVER
