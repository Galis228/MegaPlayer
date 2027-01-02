package com.megaplayer.shared.playback.sponsorblock

import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SponsorBlockBehavior
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import kotlin.math.roundToInt

private const val MAX_CONFIG_LENGTH = 1024 * 1024
private const val USUAL_NOTICE_SECONDS = 4
private val prettyJson = Json { prettyPrint = true }

/** The settings the SponsorBlock browser extension also has. What is null was not in the text and stays as it is. */
data class SponsorBlockConfig(
    val behaviors: Map<String, SponsorBlockBehavior>? = null,
    val colors: Map<String, Int> = emptyMap(),
    val shortestSeconds: Int? = null,
    val undoSeconds: Int? = null,
    val showRealLength: Boolean? = null,
    val server: String? = null,
    val userId: String? = null,
)

/** The settings as the text the extension writes and reads. [withUserId] adds the ID, which is as good as a password. */
fun exportSponsorBlockConfig(
    settings: Settings = Settings.shared,
    withUserId: Boolean = false,
): String {
    val colors = sponsorBlockColors(settings.sponsorBlockColors)
    val config =
        buildJsonObject {
            if (withUserId) settings.sponsorBlockUserId.takeIf(::isSponsorBlockUserId)?.let { put("userID", it) }
            put("serverAddress", sponsorBlockServer(settings))
            put("minDuration", settings.sponsorBlockShortestSeconds)
            put("dontShowNotice", settings.sponsorBlockUndoSeconds == 0)
            put("skipNoticeDuration", settings.sponsorBlockUndoSeconds.takeIf { it > 0 } ?: USUAL_NOTICE_SECONDS)
            put("showTimeWithSkips", settings.sponsorBlockShowRealLength)
            putJsonArray("categorySelections") {
                sponsorBlockBehaviors(settings.sponsorBlockActions).forEach { (category, behavior) ->
                    val option = behavior.option ?: return@forEach
                    addJsonObject {
                        put("name", category)
                        put("option", option)
                    }
                }
            }
            // The extension replaces this object as a whole, so it also needs the colors of marks that are being made.
            putJsonObject("barTypes") {
                putJsonObject("preview-chooseACategory") {
                    put("color", "#ffffff")
                    put("opacity", "0.7")
                }
                colors.forEach { (category, color) ->
                    for (name in listOf(category, "preview-$category")) {
                        putJsonObject(name) {
                            put("color", "#" + hexColor(color).lowercase())
                            put("opacity", "0.7")
                        }
                    }
                }
            }
        }
    return prettyJson.encodeToString(JsonObject.serializer(), config)
}

/** Reads a text made by [exportSponsorBlockConfig] or by the extension. Null when it is neither. */
fun parseSponsorBlockConfig(text: String): SponsorBlockConfig? {
    if (text.length > MAX_CONFIG_LENGTH) return null
    val json =
        try {
            Json.parseToJsonElement(text) as? JsonObject
        } catch (_: SerializationException) {
            null
        } ?: return null
    val config =
        SponsorBlockConfig(
            behaviors = (json["categorySelections"] as? JsonArray)?.let(::readBehaviors),
            colors = (json["barTypes"] as? JsonObject)?.let(::readColors).orEmpty(),
            shortestSeconds = json.value("minDuration")?.doubleOrNull?.seconds(MAX_SPONSOR_BLOCK_SHORTEST_SECONDS),
            undoSeconds =
                if (json.value("dontShowNotice")?.booleanOrNull == true) {
                    0
                } else {
                    json
                        .value("skipNoticeDuration")
                        ?.doubleOrNull
                        ?.seconds(MAX_SPONSOR_BLOCK_NOTICE_SECONDS)
                        ?.coerceAtLeast(1)
                },
            showRealLength = json.value("showTimeWithSkips")?.booleanOrNull,
            server = json.value("serverAddress")?.contentOrNull?.let(::normalizeSponsorBlockServer),
            userId = json.value("userID")?.contentOrNull?.takeIf(::isSponsorBlockUserId),
        )
    return config.takeIf { it != SponsorBlockConfig() }
}

fun Settings.applySponsorBlockConfig(config: SponsorBlockConfig) {
    config.behaviors?.let { sponsorBlockActions = saveSponsorBlockBehaviors(it) }
    config.colors.forEach { (category, color) -> sponsorBlockColors = withSponsorBlockColor(sponsorBlockColors, category, color) }
    config.shortestSeconds?.let { sponsorBlockShortestSeconds = it }
    config.undoSeconds?.let { sponsorBlockUndoSeconds = it }
    config.showRealLength?.let { sponsorBlockShowRealLength = it }
    config.server?.let { sponsorBlockServer = it }
    config.userId?.let { sponsorBlockUserId = it }
}

/** The numbers of the extension: 0 only marks, 1 offers a button, 2 skips. A kind it does not list is off. */
private val SponsorBlockBehavior.option: Int?
    get() =
        when (this) {
            SponsorBlockBehavior.ALWAYS, SponsorBlockBehavior.ONCE -> 2
            SponsorBlockBehavior.BUTTON -> 1
            SponsorBlockBehavior.MARK -> 0
            SponsorBlockBehavior.OFF -> null
        }

private fun readBehaviors(selections: JsonArray): Map<String, SponsorBlockBehavior> {
    val options =
        selections
            .filterIsInstance<JsonObject>()
            .mapNotNull { selection -> selection.value("name")?.contentOrNull?.let { it to selection.value("option")?.intOrNull } }
            .toMap()
    return sponsorBlockKindIds.associateWith { category ->
        when (options[category]) {
            2 -> if (category == SPONSOR_BLOCK_HIGHLIGHT) SponsorBlockBehavior.BUTTON else SponsorBlockBehavior.ALWAYS
            1 -> SponsorBlockBehavior.BUTTON
            0 -> SponsorBlockBehavior.MARK
            else -> SponsorBlockBehavior.OFF
        }
    }
}

private fun readColors(types: JsonObject): Map<String, Int> =
    sponsorBlockKindIds
        .mapNotNull { category ->
            val color = (types[category] as? JsonObject)?.value("color")?.contentOrNull?.let(::parseHexColor)
            color?.let { category to it }
        }.toMap()

private fun JsonObject.value(name: String): JsonPrimitive? = this[name] as? JsonPrimitive

private fun Double.seconds(max: Int): Int? = takeIf { it.isFinite() }?.coerceIn(0.0, max.toDouble())?.roundToInt()
