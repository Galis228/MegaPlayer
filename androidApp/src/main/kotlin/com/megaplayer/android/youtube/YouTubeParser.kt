package com.megaplayer.android.youtube

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.net.URLDecoder
import kotlin.io.encoding.Base64

/**
 * Reads the web version of YouTube. Lists are found by the names of their entries instead of full paths,
 * because YouTube often moves the same entries into another wrapper.
 */
internal object YouTubeParser {
    // These hold pop-up menus and panels whose entries and tokens belong to other lists.
    private val skippedKeys = setOf("onTap", "engagementPanels", "header", "frameworkUpdates", "topbar", "menuButton", "adSlotRenderer")

    fun page(root: JsonElement?): YouTubePage {
        val items = mutableListOf<YouTubeItem>()
        val shorts = mutableListOf<YouTubeShort>()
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

                "shortsLockupViewModel" -> {
                    short(value)?.let(shorts::add)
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
        return YouTubePage(items.distinctBy { it::class to it.id }, continuation, shorts.distinctBy { it.id })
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
        val description = description(root, results["results"], primary)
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
                        subscribed =
                            results["results"].first("subscribeButtonRenderer")?.let { it["subscribed"].boolean() } ?: subscribed(root),
                        bell = bell(root, id),
                    )
                },
            related = page(results["secondaryResults"]),
            rating = rating(primary),
            likes = likes(primary),
            commentsToken =
                results["results"]
                    .all("itemSectionRenderer")
                    .firstOrNull { it["sectionIdentifier"].string() == "comment-item-section" }
                    .first("continuationCommand")["token"]
                    .string(),
            commentCount =
                root["engagementPanels"]
                    .all("engagementPanelSectionListRenderer")
                    .firstOrNull { it["panelIdentifier"].string() == "engagement-panel-comments-section" }
                    .first("contextualInfo")
                    .text(),
            description = description,
            chapters = chapters(root).ifEmpty { YouTubeChapters.fromDescription(description.text) },
        )
    }

    /** The author's parts of the video, or the ones YouTube found itself: first from the seek bar, then from the panel with the list. */
    private fun chapters(root: JsonObject): List<YouTubeChapter> {
        val markers = root["playerOverlays"].first("markersMap") as? JsonArray
        val onBar =
            CHAPTER_MARKERS
                .firstNotNullOfOrNull { key -> markers?.firstOrNull { it["key"].string() == key } }
                .all("chapterRenderer")
                .mapNotNull { chapter ->
                    YouTubeChapter(
                        title = chapter["title"].text().ifBlank { return@mapNotNull null },
                        startMs = chapter["timeRangeStartMillis"].string()?.toLongOrNull() ?: return@mapNotNull null,
                        thumbnail = chapter["thumbnail"]["thumbnails"].image(),
                    )
                }
        if (onBar.size > 1) return onBar
        val panels = root["engagementPanels"].all("engagementPanelSectionListRenderer")
        return CHAPTER_PANELS
            .firstNotNullOfOrNull { id -> panels.firstOrNull { it["panelIdentifier"].string() == id || it["targetId"].string() == id } }
            .all("macroMarkersListItemRenderer")
            .mapNotNull { chapter ->
                val seconds = chapter["onTap"].first("startTimeSeconds").string()?.toLongOrNull()
                YouTubeChapter(
                    title = chapter["title"].text().ifBlank { return@mapNotNull null },
                    startMs =
                        seconds?.times(
                            1000,
                        ) ?: YouTubeChapters.parseTime(chapter["timeDescription"].text()) ?: return@mapNotNull null,
                    thumbnail = chapter["thumbnail"]["thumbnails"].image(),
                )
            }.distinctBy { it.startMs }
            .takeIf { it.size > 1 }
            .orEmpty()
    }

    /** The small frames shown while seeking, from the answer that also has the streams. Live streams have another kind. */
    fun storyboard(root: JsonObject): YouTubeStoryboard? {
        val spec = root["storyboards"]["playerStoryboardSpecRenderer"]["spec"].string() ?: return null
        val seconds = root["videoDetails"]["lengthSeconds"].string()?.toLongOrNull() ?: 0
        return YouTubeStoryboard.parse(spec, seconds * 1000)
    }

    private fun description(
        root: JsonObject,
        results: JsonElement?,
        primary: JsonElement?,
    ): YouTubeDescription {
        val body = results.first("attributedDescription")
        val text = body["content"].string().orEmpty()
        val videoId = root["currentVideoEndpoint"]["watchEndpoint"]["videoId"].string()
        val links =
            (body["commandRuns"] as? JsonArray).orEmpty().mapNotNull { run ->
                val start = (run["startIndex"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
                val length = (run["length"] as? JsonPrimitive)?.intOrNull ?: return@mapNotNull null
                val target = linkTarget(run["onTap"]["innertubeCommand"], videoId) ?: return@mapNotNull null
                YouTubeLink(start, start + length, target).takeIf { start >= 0 && length > 0 && it.end <= text.length }
            }
        return YouTubeDescription(
            text = text,
            links = links,
            views = primary["viewCount"]["videoViewCountRenderer"]["viewCount"].text(),
            date = primary["dateText"].text(),
        )
    }

    private fun linkTarget(
        command: JsonElement?,
        videoId: String?,
    ): YouTubeLinkTarget? {
        command["urlEndpoint"]["url"].string()?.let { return YouTubeLinkTarget.Web(directUrl(it)) }
        val watch = command["watchEndpoint"]
        watch["videoId"].string()?.let { id ->
            val seconds = (watch["startTimeSeconds"] as? JsonPrimitive)?.intOrNull ?: 0
            return if (id == videoId) YouTubeLinkTarget.Moment(seconds * 1000L) else YouTubeLinkTarget.Video(id)
        }
        val channel = command["browseEndpoint"]["browseId"].string()?.takeIf { it.startsWith("UC") }
        return channel?.let(YouTubeLinkTarget::Channel)
    }

    /** YouTube sends links through a page of its own that asks whether to leave; this is where they lead. */
    private fun directUrl(url: String): String {
        if ("youtube.com/redirect?" !in url) return url
        val target =
            url
                .substringAfter('?')
                .split('&')
                .firstOrNull { it.startsWith("q=") }
                ?.removePrefix("q=")
        return target?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() } ?: url
    }

    private fun rating(entry: JsonElement?): YouTubeRating =
        when (entry.first("likeStatusEntity")["likeStatus"].string()) {
            "LIKE" -> YouTubeRating.Like
            "DISLIKE" -> YouTubeRating.Dislike
            else -> YouTubeRating.None
        }

    /** The number on the like button; without likes it holds a word instead. */
    private fun likes(entry: JsonElement?): String =
        entry
            .first("likeButtonViewModel")
            .first("buttonViewModel")["title"]
            .string()
            ?.takeIf { title -> title.any(Char::isDigit) }
            .orEmpty()

    /** The account's subscriptions from the side menu, where channels with new videos are marked. */
    fun subscriptions(root: JsonObject): List<YouTubeChannel> =
        root
            .all("guideSubscriptionsSectionRenderer")
            .flatMap { it.all("guideEntryRenderer") }
            .mapNotNull { entry ->
                val id = entry["navigationEndpoint"]["browseEndpoint"]["browseId"].string()?.takeIf { it.startsWith("UC") }
                YouTubeChannel(
                    id = id ?: return@mapNotNull null,
                    name = entry["formattedTitle"].text(),
                    avatar = entry["thumbnail"]["thumbnails"].image(),
                    hasNew = entry["presentationStyle"].string() == "GUIDE_ENTRY_PRESENTATION_STYLE_NEW_CONTENT",
                    subscribed = true,
                )
            }.distinctBy { it.id }

    fun topics(root: JsonObject): List<YouTubeTopic> {
        val old =
            root.all("chipCloudChipRenderer").mapNotNull { chip ->
                val token = chip["navigationEndpoint"].first("continuationCommand")["token"].string() ?: return@mapNotNull null
                YouTubeTopic(chip["text"].text(), token).takeUnless { chip["isSelected"].boolean() }
            }
        return old.ifEmpty {
            root["contents"].all("chipViewModel").mapNotNull { chip ->
                val token = chip["tapCommand"].first("continuationCommand")["token"].string() ?: return@mapNotNull null
                YouTubeTopic(chip["text"].string().orEmpty(), token).takeUnless { chip["selected"].boolean() }
            }
        }
    }

    /** True when YouTube answered as to a stranger although the request was signed. */
    fun isSignedOut(root: JsonObject): Boolean = root["responseContext"]["mainAppWebResponseContext"]["loggedOut"].boolean()

    fun shorts(root: JsonObject): YouTubeShortsPage {
        val own = root["replacementEndpoint"]["reelWatchEndpoint"]
        val next = (root["entries"] as? JsonArray).orEmpty().mapNotNull { it["command"]["reelWatchEndpoint"] }
        return YouTubeShortsPage(
            shorts =
                (listOfNotNull(own) + next).filterNot { it["adClientParams"]["isAd"].boolean() }.mapNotNull { reel ->
                    val id = reel["videoId"].string() ?: return@mapNotNull null
                    YouTubeShort(id, thumbnail = reel["thumbnail"]["thumbnails"].image() ?: thumbnailUrl(id))
                },
            continuation =
                root["sequenceContinuation"].string()
                    ?: root["continuationEndpoint"]["continuationCommand"]["token"].string(),
        )
    }

    fun shortDetails(root: JsonObject): YouTubeShortDetails {
        val overlay = root["overlay"]["reelPlayerOverlayRenderer"]
        val bar = overlay.first("reelChannelBarViewModel")
        val buttons = overlay.first("reelActionBarViewModel")
        return YouTubeShortDetails(
            title = overlay.first("shortsVideoTitleViewModel")["text"]["content"].string().orEmpty(),
            channel =
                bar.first("browseEndpoint")["browseId"].string()?.let { id ->
                    YouTubeChannel(
                        id = id,
                        name = bar["channelName"]["content"].string().orEmpty(),
                        avatar = bar.first("sources").image(),
                        subscribed = subscribed(root),
                    )
                },
            likes = likes(buttons),
            comments =
                buttons
                    .all("buttonViewModel")
                    .firstOrNull { it["iconName"].string() == "SHORTS_COMMENT" }["title"]
                    .string()
                    ?.takeIf { title -> title.any(Char::isDigit) }
                    .orEmpty(),
            rating = rating(overlay),
            commentsToken =
                root["engagementPanels"]
                    .all("engagementPanelSectionListRenderer")
                    .firstOrNull { it["identifier"]["tag"].string() == "shorts-comments-panel" }
                    .first("continuationCommand")["token"]
                    .string(),
        )
    }

    private fun subscribed(root: JsonObject): Boolean = root["frameworkUpdates"].first("subscriptionStateEntity")["subscribed"].boolean()

    /**
     * The choices of the bell: entries of a pop-up menu in older answers and of a sheet in newer ones.
     * A page can offer other channels too, so only the commands of this one are taken.
     */
    internal fun bell(
        root: JsonObject,
        channelId: String,
    ): YouTubeBell? {
        val commands = mutableMapOf<YouTubeBellLevel, String>()
        var current: YouTubeBellLevel? = null
        (root.all("menuServiceItemRenderer") + root.all("listItemViewModel")).forEach { entry ->
            val params = entry.first("modifyChannelNotificationPreferenceEndpoint")["params"].string() ?: return@forEach
            val command = bellCommand(params)
            if (command != null && command.first != channelId) return@forEach
            val icon = entry["icon"]["iconType"].string() ?: entry["leadingImage"].first("imageName").string()
            val level = command?.second ?: BELL_ICONS[icon] ?: return@forEach
            commands.getOrPut(level) { params }
            if (entry["isSelected"].boolean()) current = level
        }
        if (commands.isEmpty()) return null
        return YouTubeBell(current ?: oldBellState(root, channelId) ?: newBellState(root), commands)
    }

    private fun oldBellState(
        root: JsonObject,
        channelId: String,
    ): YouTubeBellLevel? {
        val button =
            root.all("subscriptionNotificationToggleButtonRenderer").firstOrNull { button ->
                button.all("modifyChannelNotificationPreferenceEndpoint").any {
                    it["params"].string()?.let(::bellCommand)?.first == channelId
                }
            }
        val state = button["currentStateId"].string() ?: return null
        val icon = (button["states"] as? JsonArray)?.firstOrNull { it["stateId"].string() == state }.first("iconType").string()
        return BELL_ICONS[icon]
    }

    /** Newer pages keep the state apart from the button, among the updates of the page. */
    private fun newBellState(root: JsonObject): YouTubeBellLevel? {
        val found = mutableSetOf<YouTubeBellLevel>()
        walk(root["frameworkUpdates"]) { key, value ->
            if (key.contains("notification", ignoreCase = true)) {
                val state = value.string().orEmpty()
                BELL_STATES.entries.firstOrNull { state.endsWith(it.key) }?.let { found += it.value }
            }
            true
        }
        return found.singleOrNull()
    }

    /** The channel and the choice inside a command: field 1 is the channel, field 2 holds the number of the choice. */
    private fun bellCommand(params: String): Pair<String, YouTubeBellLevel?>? {
        val bytes = protobuf(params.replace("+", "%2B")) ?: return null
        if (bytes.size < 2 || bytes[0] != CHANNEL_FIELD || bytes[1] !in 1..bytes.size - 2) return null
        val end = 2 + bytes[1]
        val level = if (bytes.size > end + 3 && bytes[end] == TAB_FIELD && bytes[end + 2] == NUMBER_FIELD) bytes[end + 3].toInt() else 0
        return bytes.decodeToString(2, end) to BELL_NUMBERS[level]
    }

    private fun protobuf(params: String): ByteArray? =
        runCatching {
            val text = URLDecoder.decode(params, "UTF-8").replace('+', '-').replace('/', '_')
            Base64.UrlSafe.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL).decode(text)
        }.getOrNull()

    fun comments(root: JsonObject): YouTubeCommentsPage {
        val updates = root["frameworkUpdates"]
        val texts = updates.all("commentEntityPayload").associateBy { it["properties"]["commentId"].string() }
        val states = updates.all("engagementToolbarStateEntityPayload").associateBy { it["key"].string() }
        val commands = updates.all("engagementToolbarSurfaceEntityPayload").associateBy { it["key"].string() }

        fun comment(
            view: JsonElement?,
            replies: JsonElement?,
        ): YouTubeComment? {
            val id = view["commentId"].string() ?: return null
            val entry = texts[id] ?: return null
            val author = entry["author"]
            val toolbar = entry["toolbar"]
            val surface = commands[view["toolbarSurfaceKey"].string()]
            return YouTubeComment(
                id = id,
                author = author["displayName"].string().orEmpty(),
                avatar = author["avatarThumbnailUrl"].string(),
                channelId = author["channelId"].string(),
                text = entry["properties"]["content"]["content"].string().orEmpty(),
                age = entry["properties"]["publishedTime"].string().orEmpty(),
                likes = toolbar["likeCountNotliked"].string().orEmpty().trim(),
                liked = states[view["toolbarStateKey"].string()]["likeState"].string() == "TOOLBAR_LIKE_STATE_LIKED",
                replyCount = toolbar["replyCount"].string().orEmpty().trim(),
                repliesToken = replies.first("continuationCommand")["token"].string(),
                likeAction = surface["likeCommand"].first("performCommentActionEndpoint")["action"].string(),
                unlikeAction = surface["unlikeCommand"].first("performCommentActionEndpoint")["action"].string(),
                replyParams = surface["replyCommand"].first("createCommentReplyEndpoint")["createReplyParams"].string(),
            )
        }
        val comments = mutableListOf<YouTubeComment>()
        var continuation: String? = null
        walk(root) { key, value ->
            when (key) {
                "commentThreadRenderer" -> {
                    comment(value["commentViewModel"]["commentViewModel"], value["replies"])?.let(comments::add)
                }

                "commentViewModel" -> {
                    comment(value, null)?.let(comments::add)
                }

                "continuationItemRenderer" -> {
                    continuation = value.first("continuationCommand")["token"].string() ?: continuation
                }

                else -> {
                    return@walk true
                }
            }
            false
        }
        return YouTubeCommentsPage(comments, continuation, root.first("commentsHeaderRenderer")["countText"].text())
    }

    fun notifications(root: JsonObject): List<YouTubeNotification> =
        root
            .all("notificationRenderer")
            .mapNotNull { entry ->
                YouTubeNotification(
                    id = entry["notificationId"].string() ?: return@mapNotNull null,
                    text = entry["shortMessage"].text(),
                    age = entry["sentTimeText"].text(),
                    avatar = entry["thumbnail"]["thumbnails"].image(),
                    thumbnail = entry["videoThumbnail"]["thumbnails"].image(),
                    videoId =
                        entry["navigationEndpoint"].first("watchEndpoint")["videoId"].string()
                            ?: entry["navigationEndpoint"].first("reelWatchEndpoint")["videoId"].string(),
                    unread = !entry["read"].boolean(),
                    aboutComment = isAboutComment(entry["navigationEndpoint"]),
                )
            }.distinctBy { it.id }

    private fun isAboutComment(endpoint: JsonElement?): Boolean =
        endpoint.first("linkedCommentId") != null || endpoint.first("getCommentsFromInboxCommand") != null ||
            endpoint.all("url").any { it.string()?.contains(COMMENT_LINK) == true }

    fun unseenNotifications(root: JsonObject): Int = (root.first("unseenCount") as? JsonPrimitive)?.intOrNull ?: 0

    fun saveTargets(root: JsonObject): List<YouTubeSaveTarget> =
        root.all("playlistAddToOptionRenderer").mapNotNull { entry ->
            YouTubeSaveTarget(
                id = entry["playlistId"].string() ?: return@mapNotNull null,
                title = entry["title"].text(),
                contains = entry["containsSelectedVideos"].string() == "ALL",
            )
        }

    /** The addresses that tell YouTube what is being watched. */
    fun tracking(root: JsonObject): Pair<String, String?>? {
        val tracking = root["playbackTracking"]
        val playback = tracking["videostatsPlaybackUrl"]["baseUrl"].string() ?: return null
        return playback to tracking["videostatsWatchtimeUrl"]["baseUrl"].string()
    }

    private fun short(entry: JsonElement): YouTubeShort? {
        val id = entry["onTap"].first("reelWatchEndpoint")["videoId"].string() ?: return null
        val text = entry["overlayMetadata"]
        return YouTubeShort(
            id = id,
            title = text["primaryText"]["content"].string().orEmpty(),
            views = text["secondaryText"]["content"].string().orEmpty(),
            thumbnail = entry["thumbnailViewModel"].first("sources").image() ?: entry["thumbnail"]["sources"].image() ?: thumbnailUrl(id),
            sponsorsOnly = isSponsorsOnly(entry),
        )
    }

    private fun dismissToken(entry: JsonElement): String? =
        (entry.all("listItemViewModel") + entry.all("menuServiceItemRenderer"))
            .firstOrNull { item ->
                item["icon"]["iconType"].string() == "NOT_INTERESTED" ||
                    item["leadingImage"].first("imageName").string() == "NOT_INTERESTED"
            }.first("feedbackToken")
            .string()

    fun channelPage(
        root: JsonObject,
        channelId: String,
    ): YouTubeChannelPage {
        val header = root["header"]
        val pageHeader = header.first("pageHeaderViewModel")
        // Older answers have the first of these headers, the channels made by YouTube itself still have the second.
        val old = header["c4TabbedHeaderRenderer"] ?: header.first("topicChannelDetailsRenderer")
        val metadata = root["metadata"]["channelMetadataRenderer"]
        val rows = metadataRows(pageHeader["metadata"]).flatten()
        val facts =
            rows.filterNot { it.startsWith("@") }.ifEmpty {
                listOf((old["subscriberCountText"] ?: old["subtitle"]).text(), old["videosCountText"].text()).filter(String::isNotBlank)
            }
        val handle =
            rows.firstOrNull { it.startsWith("@") }
                ?: old["channelHandleText"].text().ifBlank { null }
                ?: metadata["vanityChannelUrl"]
                    .string()
                    ?.substringAfterLast('/')
                    ?.takeIf { it.startsWith("@") }
        val channel =
            YouTubeChannel(
                id = channelId,
                name = metadata["title"].string() ?: header["pageHeaderRenderer"]["pageTitle"].string().orEmpty(),
                avatar =
                    pageHeader["image"].first("sources").image()
                        ?: old["avatar"]["thumbnails"].image()
                        ?: metadata["avatar"]["thumbnails"].image(),
                subscribers = facts.firstOrNull().orEmpty(),
                subscribed = subscribed(root),
                bell = bell(root, channelId),
            )
        return YouTubeChannelPage(
            channel = channel,
            banner = pageHeader["banner"].first("sources").image() ?: old["banner"]["thumbnails"].image(),
            videoCount = facts.getOrNull(1).orEmpty(),
            sorts = sorts(root),
            videos = page(root["contents"]).withChannel(channel),
            handle = handle.orEmpty(),
            verified =
                pageHeader["title"].all("imageName").any { it.string() in VERIFIED_ICONS } ||
                    old["badges"].all("style").any { it.string()?.contains("VERIFIED") == true },
            description =
                metadata["description"].string()?.trim()?.ifBlank { null }
                    ?: pageHeader["description"]
                        .first("description")["content"]
                        .string()
                        .orEmpty()
                        .trim(),
            links =
                pageHeader["attribution"]["attributionViewModel"].let { links ->
                    listOf(links["text"], links["suffix"]).mapNotNull { it["content"].string()?.trim()?.ifBlank { null } }.joinToString(" ")
                },
            aboutToken =
                listOf(pageHeader["description"], pageHeader["attribution"]).firstNotNullOfOrNull {
                    it.first("showEngagementPanelEndpoint").first("continuationCommand")["token"].string()
                },
            tabs = tabs(root),
            selected = root["contents"].all("tabRenderer").firstOrNull { it["selected"].boolean() }?.let { channelTab(it["endpoint"]) },
        )
    }

    private fun tabs(root: JsonObject): Map<YouTubeChannelTab, String> =
        root["contents"]
            .all("tabRenderer")
            .mapNotNull { tab ->
                val params = tab["endpoint"]["browseEndpoint"]["params"].string() ?: return@mapNotNull null
                channelTab(tab["endpoint"])?.let { it to URLDecoder.decode(params, "UTF-8") }
            }.toMap()

    /** The tab that [endpoint] of a channel opens. Its parameters begin with the name of the tab, whatever the language is. */
    private fun channelTab(endpoint: JsonElement?): YouTubeChannelTab? {
        val params = endpoint["browseEndpoint"]["params"].string() ?: return null
        val bytes = protobuf(params) ?: return null
        // Field 2 of a protobuf message: its number, the length and the text.
        if (bytes.size < 2 || bytes[0] != TAB_FIELD || bytes[1] !in 1..bytes.size - 2) return null
        val key = bytes.decodeToString(2, 2 + bytes[1])
        return if (key == "community") YouTubeChannelTab.Posts else YouTubeChannelTab.entries.firstOrNull { it.key == key }
    }

    /** The orders offered above a list of a channel. */
    fun sorts(root: JsonObject): List<YouTubeSort> {
        val new =
            root["contents"].all("chipViewModel").mapNotNull { chip ->
                val token = chip["tapCommand"].first("continuationCommand")["token"].string() ?: return@mapNotNull null
                YouTubeSort(chip["text"].string().orEmpty(), token, chip["selected"].boolean())
            }
        return new.ifEmpty {
            root["contents"].all("chipCloudChipRenderer").mapNotNull { chip ->
                val token = chip["navigationEndpoint"].first("continuationCommand")["token"].string() ?: return@mapNotNull null
                YouTubeSort(chip["text"].text(), token, chip["isSelected"].boolean())
            }
        }
    }

    /** The first page of a channel or its posts: the trailer, titled shelves and posts in their order. */
    fun channelItems(
        root: JsonElement?,
        channel: YouTubeChannel,
    ): YouTubePage {
        val items = mutableListOf<YouTubeItem>()
        var continuation: String? = null
        walk(root) { key, value ->
            val item =
                when (key) {
                    "channelVideoPlayerRenderer" -> trailer(value)
                    "channelFeaturedContentRenderer", "shelfRenderer", "richShelfRenderer", "reelShelfRenderer" -> shelf(value, channel)
                    "backstagePostRenderer", "postRenderer" -> post(value)
                    "gridChannelRenderer", "channelRenderer" -> channel(value)
                    "videoRenderer", "compactVideoRenderer", "gridVideoRenderer" -> video(value)
                    "lockupViewModel" -> lockup(value) ?: shortLockup(value)
                    "shortsLockupViewModel" -> short(value)
                    "continuationItemRenderer" -> null.also { continuation = continuationToken(value) ?: continuation }
                    else -> return@walk true
                }
            item?.let(items::add)
            false
        }
        return YouTubePage(items.distinctBy { it::class to it.id }, continuation).withChannel(channel)
    }

    private fun trailer(entry: JsonElement): YouTubeTrailer? {
        val id = entry["videoId"].string() ?: return null
        return YouTubeTrailer(
            video =
                YouTubeVideo(
                    id = id,
                    title = entry["title"].text(),
                    thumbnail = thumbnailUrl(id),
                    views = entry["viewCountText"].text(),
                    age = entry["publishedTimeText"].text(),
                ),
            description = entry["description"].text().trim(),
        )
    }

    private fun shelf(
        entry: JsonElement,
        channel: YouTubeChannel,
    ): YouTubeShelf? {
        val items = channelItems(entry["content"] ?: entry["contents"] ?: entry["items"], channel).items
        if (items.isEmpty()) return null
        val title = entry["title"].text()
        val endpoint =
            entry["endpoint"] ?: (entry["title"]["runs"] as? JsonArray)?.firstNotNullOfOrNull { it["navigationEndpoint"] }
        val target = endpoint["browseEndpoint"]["browseId"].string()
        return YouTubeShelf(
            // Two shelves of one channel may have the same title.
            id = "$title:${items.first().id}",
            title = title,
            items = items,
            playlistId = target?.takeIf { it.startsWith("VL") }?.removePrefix("VL"),
            tab = if (target == channel.id) channelTab(endpoint) else null,
        )
    }

    /** Some shelves have short videos among the ordinary ones, written in the same way. */
    private fun shortLockup(entry: JsonElement): YouTubeShort? {
        if (entry["contentType"].string() != "LOCKUP_CONTENT_TYPE_SHORT") return null
        val id = entry["contentId"].string() ?: return null
        val metadata = entry["metadata"]["lockupMetadataViewModel"]
        return YouTubeShort(
            id = id,
            title = metadata["title"]["content"].string().orEmpty(),
            views =
                metadataRows(metadata["metadata"])
                    .lastOrNull()
                    ?.firstOrNull()
                    .orEmpty(),
            thumbnail = entry["contentImage"].first("sources").image() ?: thumbnailUrl(id),
            sponsorsOnly = isSponsorsOnly(entry),
        )
    }

    private fun post(entry: JsonElement): YouTubePost? {
        val attachment = entry["backstageAttachment"]
        val poll = attachment["pollRenderer"]
        var text = ""
        val links = mutableListOf<YouTubeLink>()
        (entry["contentText"]["runs"] as? JsonArray).orEmpty().forEach { run ->
            val part = run["text"].string().orEmpty()
            val target = linkTarget(run["navigationEndpoint"], null)
            if (target != null && part.isNotEmpty()) links += YouTubeLink(text.length, text.length + part.length, target)
            text += part
        }
        return YouTubePost(
            id = entry["postId"].string() ?: return null,
            author = entry["authorText"].text(),
            avatar = entry["authorThumbnail"]["thumbnails"].image(),
            text = text.ifEmpty { entry["contentText"].text() },
            links = links,
            age = entry["publishedTimeText"].text(),
            likes = entry["voteCount"].text(),
            comments = entry["actionButtons"].first("replyButton").first("buttonRenderer")["text"].text(),
            images = attachment.all("backstageImageRenderer").mapNotNull { it["image"]["thumbnails"].image() },
            video = attachment["videoRenderer"]?.let(::video) ?: attachment["lockupViewModel"]?.let(::lockup) as? YouTubeVideo,
            choices = (poll["choices"] as? JsonArray).orEmpty().map { it["text"].text() }.filter(String::isNotBlank),
            votes = poll["totalVotes"].text(),
        )
    }

    fun channelAbout(root: JsonObject): YouTubeChannelAbout {
        val about = root.first("aboutChannelViewModel") ?: return oldAbout(root.first("channelAboutFullMetadataRenderer"))
        return YouTubeChannelAbout(
            description = about["description"].string().orEmpty().trim(),
            links =
                about["links"].all("channelExternalLinkViewModel").mapNotNull { entry ->
                    val label = entry["link"]["content"].string().orEmpty()
                    val url = entry["link"].first("urlEndpoint")["url"].string() ?: return@mapNotNull null
                    YouTubeChannelLink(entry["title"]["content"].string().orEmpty().ifBlank { label }, label, directUrl(url))
                },
            joined = about["joinedDateText"]["content"].string().orEmpty(),
            country = about["country"].string().orEmpty(),
            views = about["viewCountText"].string().orEmpty(),
            subscribers = about["subscriberCountText"].string().orEmpty(),
            videoCount = about["videoCountText"].string().orEmpty(),
            address = about["canonicalChannelUrl"].string().orEmpty(),
        )
    }

    private fun oldAbout(about: JsonElement?): YouTubeChannelAbout =
        YouTubeChannelAbout(
            description = about["description"].text().trim(),
            links =
                (about["primaryLinks"] as? JsonArray).orEmpty().mapNotNull { entry ->
                    val url = directUrl(entry["navigationEndpoint"]["urlEndpoint"]["url"].string() ?: return@mapNotNull null)
                    YouTubeChannelLink(entry["title"].text().ifBlank { url }, url, url)
                },
            joined = about["joinedDateText"].text(),
            country = about["country"].text(),
            views = about["viewCountText"].text(),
            address = about["canonicalChannelUrl"].string().orEmpty(),
        )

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
        val sponsorsOnly = isSponsorsOnly(entry)
        if (entry["upcomingEventData"] != null) return null
        if (!sponsorsOnly && entry["isPlayable"]?.let { !it.boolean() } == true) return null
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
            sponsorsOnly = sponsorsOnly,
            watched = watched(entry.first("thumbnailOverlayResumePlaybackRenderer")["percentDurationWatched"]),
            dismissToken = dismissToken(entry),
        )
    }

    /** Told by the style of the badge, because its text depends on the language. */
    private fun isSponsorsOnly(entry: JsonElement): Boolean =
        entry.all("badgeViewModel").any { it["badgeStyle"].string() == "BADGE_MEMBERS_ONLY" } ||
            entry.all("metadataBadgeRenderer").any { it["style"].string() == "BADGE_STYLE_TYPE_MEMBERS_ONLY" }

    /** Whether the answer of the player refuses the video because it is only for paying members of the channel. */
    fun refusedForSponsors(root: JsonObject): Boolean =
        root["playabilityStatus"]["errorScreen"].first("offerId").string() == "sponsors_only_video"

    private fun watched(percent: JsonElement?): Int? = (percent as? JsonPrimitive)?.intOrNull?.takeIf { it > 0 }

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
                    sponsorsOnly = isSponsorsOnly(entry),
                    watched = watched(entry["contentImage"].first("thumbnailOverlayProgressBarViewModel")["startPercent"]),
                    dismissToken = dismissToken(entry),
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
    private val COMMENT_LINK = Regex("[?&]lc=")
    private const val TAB_FIELD: Byte = 0x12
    private const val CHANNEL_FIELD: Byte = 0x0A
    private const val NUMBER_FIELD: Byte = 0x08
    private val BELL_NUMBERS = mapOf(1 to YouTubeBellLevel.Personalized, 2 to YouTubeBellLevel.All, 3 to YouTubeBellLevel.Off)
    private val BELL_ICONS =
        mapOf(
            "NOTIFICATIONS_ACTIVE" to YouTubeBellLevel.All,
            "NOTIFICATIONS_NONE" to YouTubeBellLevel.Personalized,
            "NOTIFICATIONS_OFF" to YouTubeBellLevel.Off,
        )
    private val BELL_STATES =
        mapOf(
            "_ALL" to YouTubeBellLevel.All,
            "_OCCASIONAL" to YouTubeBellLevel.Personalized,
            "_PERSONALIZED" to YouTubeBellLevel.Personalized,
            "_OFF" to YouTubeBellLevel.Off,
            "_NONE" to YouTubeBellLevel.Off,
        )
    private val VERIFIED_ICONS = setOf("CHECK_CIRCLE_FILLED", "AUDIO_BADGE")
    private val CHAPTER_MARKERS = listOf("DESCRIPTION_CHAPTERS", "AUTO_CHAPTERS")
    private val CHAPTER_PANELS =
        listOf("engagement-panel-macro-markers-description-chapters", "engagement-panel-macro-markers-auto-chapters")
    private val LENGTH = Regex("""\d+(:\d{2})+""")
}

internal fun thumbnailUrl(videoId: String): String = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

/** Channel pages do not repeat the channel in every video. */
internal fun YouTubePage.withChannel(channel: YouTubeChannel): YouTubePage =
    copy(
        items =
            items.map { item ->
                when {
                    item is YouTubeVideo && item.channel.isBlank() -> item.of(channel)
                    item is YouTubeTrailer -> item.copy(video = item.video.of(channel))
                    else -> item
                }
            },
    )

private fun YouTubeVideo.of(channel: YouTubeChannel) = copy(channel = channel.name, channelId = channel.id, channelAvatar = channel.avatar)
