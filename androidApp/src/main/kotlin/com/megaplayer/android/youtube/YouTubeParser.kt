package com.megaplayer.android.youtube

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Reads the web version of YouTube. Lists are found by the names of their entries instead of full paths,
 * because YouTube often moves the same entries into another wrapper.
 */
internal object YouTubeParser {
    // These hold pop-up menus and panels whose entries and tokens belong to other lists.
    private val skippedKeys = setOf("onTap", "engagementPanels", "header", "frameworkUpdates", "topbar", "menuButton")

    fun page(root: JsonElement?): YouTubePage {
        val items = mutableListOf<YouTubeItem>()
        var continuation: String? = null
        walk(root) { key, value ->
            when (key) {
                "videoRenderer", "compactVideoRenderer", "gridVideoRenderer", "playlistVideoRenderer" -> {
                    video(value)?.let(items::add)
                }

                "channelRenderer" -> {
                    channel(value)?.let(items::add)
                }

                "lockupViewModel" -> {
                    lockup(value)?.let(items::add)
                }

                "continuationItemRenderer" -> {
                    continuationToken(value)?.let { continuation = it }
                }

                else -> {
                    return@walk true
                }
            }
            false
        }
        return YouTubePage(items.distinctBy { it::class to it.id }, continuation)
    }

    fun watch(root: JsonObject): YouTubeWatchPage {
        val results = root["contents"]["twoColumnWatchNextResults"]
        val primary = results["results"].first("videoPrimaryInfoRenderer")
        val owner = results["results"].first("videoOwnerRenderer")
        val views =
            primary["viewCount"]["videoViewCountRenderer"].let { count ->
                count["shortViewCount"].text().ifBlank { count["viewCount"].text() }
            }
        val age = primary["relativeDateText"].text().ifBlank { primary["dateText"].text() }
        return YouTubeWatchPage(
            title = primary["title"].text(),
            meta = listOf(views, age).filter(String::isNotBlank).joinToString(" · "),
            channel =
                owner["navigationEndpoint"]["browseEndpoint"]["browseId"].string()?.let { id ->
                    YouTubeChannel(
                        id = id,
                        name = owner["title"].text(),
                        avatar = owner["thumbnail"]["thumbnails"].image(),
                        subscribers = owner["subscriberCountText"].text(),
                    )
                },
            related = page(results["secondaryResults"]),
        )
    }

    fun channelPage(
        root: JsonObject,
        channelId: String,
    ): YouTubeChannelPage {
        val header = root["header"]
        val pageHeader = header.first("pageHeaderViewModel")
        val metadata = root["metadata"]["channelMetadataRenderer"]
        val facts = metadataRows(pageHeader["metadata"]).flatten().filterNot { it.startsWith("@") }
        val sorts =
            root["contents"].all("chipViewModel").mapNotNull { chip ->
                val token = chip["tapCommand"].first("continuationCommand")["token"].string() ?: return@mapNotNull null
                YouTubeSort(chip["text"].string().orEmpty(), token, chip["selected"].boolean())
            }
        val channel =
            YouTubeChannel(
                id = channelId,
                name = metadata["title"].string() ?: header["pageHeaderRenderer"]["pageTitle"].string().orEmpty(),
                avatar = pageHeader["image"].first("sources").image() ?: metadata["avatar"]["thumbnails"].image(),
                subscribers = facts.firstOrNull().orEmpty(),
            )
        return YouTubeChannelPage(
            channel = channel,
            banner = pageHeader["banner"].first("sources").image(),
            videoCount = facts.getOrNull(1).orEmpty(),
            sorts = sorts,
            videos = page(root["contents"]).withChannel(channel),
        )
    }

    fun playlistPage(root: JsonObject): YouTubePlaylistPage =
        YouTubePlaylistPage(
            title =
                root["header"]["pageHeaderRenderer"]["pageTitle"].string()
                    ?: root["metadata"]["playlistMetadataRenderer"]["title"].string().orEmpty(),
            videos = page(root["contents"]),
        )

    private fun video(entry: JsonElement): YouTubeVideo? {
        val id = entry["videoId"].string() ?: return null
        // Premieres and planned streams cannot be watched yet.
        if (entry["upcomingEventData"] != null || entry["isPlayable"]?.let { !it.boolean() } == true) return null
        val owner = entry["ownerText"] ?: entry["shortBylineText"] ?: entry["longBylineText"]
        val live = entry["badges"].all("metadataBadgeRenderer").any { it["style"].string()?.contains("LIVE_NOW") == true }
        return YouTubeVideo(
            id = id,
            title = entry["title"].text(),
            channel = owner.text(),
            channelId = owner.first("browseEndpoint")["browseId"].string(),
            channelAvatar = entry["channelThumbnailSupportedRenderers"].first("thumbnails").image(),
            thumbnail = entry["thumbnail"]["thumbnails"].image() ?: thumbnailUrl(id),
            views = entry["shortViewCountText"].text().ifBlank { entry["viewCountText"].text() },
            age = entry["publishedTimeText"].text(),
            length = entry["lengthText"].text(),
            isLive = live,
        )
    }

    private fun channel(entry: JsonElement): YouTubeChannel? {
        val id = entry["channelId"].string() ?: return null
        // YouTube swaps these two fields: the handle often stands where the subscriber count should be.
        val facts = listOf(entry["subscriberCountText"].text(), entry["videoCountText"].text())
        return YouTubeChannel(
            id = id,
            name = entry["title"].text(),
            avatar = entry["thumbnail"]["thumbnails"].image(),
            subscribers = facts.firstOrNull { it.isNotBlank() && !it.startsWith("@") }.orEmpty(),
        )
    }

    private fun lockup(entry: JsonElement): YouTubeItem? {
        val id = entry["contentId"].string() ?: return null
        val metadata = entry["metadata"]["lockupMetadataViewModel"]
        val title = metadata["title"]["content"].string().orEmpty()
        val rows = metadataRows(metadata["metadata"])
        val badges = entry["contentImage"].all("thumbnailBadgeViewModel")
        val image = entry["contentImage"].first("sources").image()
        val channelId =
            (metadata["image"] ?: metadata["metadata"])
                .first("browseEndpoint")["browseId"]
                .string()
                ?.takeIf { it.startsWith("UC") }
        return when (entry["contentType"].string()) {
            "LOCKUP_CONTENT_TYPE_VIDEO" -> {
                val live = badges.any { it["badgeStyle"].string()?.contains("LIVE") == true }
                val length = badges.firstNotNullOfOrNull { badge -> badge["text"].string()?.takeIf(LENGTH::matches) }
                // Channel pages leave the channel name out, so the views and age are the last row, not the second.
                val facts = rows.lastOrNull().orEmpty()
                YouTubeVideo(
                    id = id,
                    title = title,
                    channel =
                        rows
                            .takeIf { it.size > 1 }
                            ?.first()
                            ?.firstOrNull()
                            .orEmpty(),
                    channelId = channelId,
                    channelAvatar = metadata["image"].first("sources").image(),
                    thumbnail = image ?: thumbnailUrl(id),
                    views = facts.getOrNull(0).orEmpty(),
                    age = facts.getOrNull(1).orEmpty(),
                    length = length.orEmpty(),
                    isLive = live,
                )
            }

            "LOCKUP_CONTENT_TYPE_PLAYLIST", "LOCKUP_CONTENT_TYPE_PODCAST", "LOCKUP_CONTENT_TYPE_SHOW" -> {
                // Mixes are generated for each viewer and have no page of their own.
                if (id.startsWith("RD")) return null
                YouTubePlaylist(
                    id = id,
                    title = title,
                    channel =
                        rows
                            .firstOrNull()
                            ?.firstOrNull()
                            ?.takeIf { rows.first().size > 1 }
                            .orEmpty(),
                    thumbnail = image,
                    count = badges.firstNotNullOfOrNull { it["text"].string() }.orEmpty(),
                )
            }

            else -> {
                null
            }
        }
    }

    private fun metadataRows(metadata: JsonElement?): List<List<String>> =
        (metadata["contentMetadataViewModel"]["metadataRows"] as? JsonArray).orEmpty().mapNotNull { row ->
            (row["metadataParts"] as? JsonArray)
                .orEmpty()
                .mapNotNull { it["text"]["content"].string()?.takeIf(String::isNotBlank) }
                .takeIf { it.isNotEmpty() }
        }

    private fun continuationToken(entry: JsonElement): String? =
        entry["continuationEndpoint"].first("continuationCommand")["token"].string()

    /** [visit] returns whether to look inside the value. */
    private fun walk(
        element: JsonElement?,
        visit: (String, JsonElement) -> Boolean,
    ) {
        when (element) {
            is JsonObject -> {
                element.forEach { (key, value) ->
                    if (key !in skippedKeys && visit(key, value)) walk(value, visit)
                }
            }

            is JsonArray -> {
                element.forEach { walk(it, visit) }
            }

            else -> {
                Unit
            }
        }
    }

    private fun JsonElement?.first(name: String): JsonElement? =
        when (this) {
            is JsonObject -> this[name] ?: values.firstNotNullOfOrNull { it.first(name) }
            is JsonArray -> firstNotNullOfOrNull { it.first(name) }
            else -> null
        }

    private fun JsonElement?.all(name: String): List<JsonElement> =
        when (this) {
            is JsonObject -> flatMap { (key, value) -> if (key == name) listOf(value) else value.all(name) }
            is JsonArray -> flatMap { it.all(name) }
            else -> emptyList()
        }

    private operator fun JsonElement?.get(name: String): JsonElement? = (this as? JsonObject)?.get(name)

    private fun JsonElement?.string(): String? = (this as? JsonPrimitive)?.contentOrNull

    private fun JsonElement?.boolean(): Boolean = (this as? JsonPrimitive)?.booleanOrNull == true

    /** YouTube text is either one string or a list of styled pieces. */
    private fun JsonElement?.text(): String =
        this["simpleText"].string()
            ?: (this["runs"] as? JsonArray)?.joinToString("") { it["text"].string().orEmpty() }.orEmpty()

    /** The largest picture up to [MAX_IMAGE_WIDTH]; bigger ones only cost traffic on a phone. */
    private fun JsonElement?.image(): String? {
        val images = (this as? JsonArray)?.filter { it["url"].string() != null }.orEmpty()

        fun width(image: JsonElement) = (image["width"] as? JsonPrimitive)?.intOrNull ?: 0
        val best = images.filter { width(it) <= MAX_IMAGE_WIDTH }.maxByOrNull(::width) ?: images.minByOrNull(::width)
        return best["url"].string()?.let { if (it.startsWith("//")) "https:$it" else it }
    }

    private const val MAX_IMAGE_WIDTH = 1300
    private val LENGTH = Regex("""\d+(:\d{2})+""")
}

internal fun thumbnailUrl(videoId: String): String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

/** Channel pages do not repeat the channel in every video. */
internal fun YouTubePage.withChannel(channel: YouTubeChannel): YouTubePage =
    copy(
        items =
            items.map { item ->
                if (item is YouTubeVideo && item.channel.isBlank()) {
                    item.copy(channel = channel.name, channelId = channel.id, channelAvatar = channel.avatar)
                } else {
                    item
                }
            },
    )
