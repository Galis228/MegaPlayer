package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.appearance_theme
import com.megaplayer.shared.generated.resources.automatic_backup
import com.megaplayer.shared.generated.resources.display_settings
import com.megaplayer.shared.generated.resources.equalizer
import com.megaplayer.shared.generated.resources.library
import com.megaplayer.shared.generated.resources.queue
import com.megaplayer.shared.generated.resources.settings_group_bar
import com.megaplayer.shared.generated.resources.settings_group_behavior
import com.megaplayer.shared.generated.resources.settings_group_cache
import com.megaplayer.shared.generated.resources.settings_group_continue
import com.megaplayer.shared.generated.resources.settings_group_downloads
import com.megaplayer.shared.generated.resources.settings_group_hide
import com.megaplayer.shared.generated.resources.settings_group_home
import com.megaplayer.shared.generated.resources.settings_group_links
import com.megaplayer.shared.generated.resources.settings_group_listening
import com.megaplayer.shared.generated.resources.settings_group_look
import com.megaplayer.shared.generated.resources.settings_group_more
import com.megaplayer.shared.generated.resources.settings_group_personal
import com.megaplayer.shared.generated.resources.settings_group_quality
import com.megaplayer.shared.generated.resources.settings_group_search
import com.megaplayer.shared.generated.resources.settings_group_shuffle
import com.megaplayer.shared.generated.resources.settings_group_size_font
import com.megaplayer.shared.generated.resources.settings_group_tempo
import com.megaplayer.shared.generated.resources.settings_group_transfer
import com.megaplayer.shared.generated.resources.settings_group_transitions
import com.megaplayer.shared.generated.resources.settings_group_translation
import com.megaplayer.shared.generated.resources.settings_updates_title
import com.megaplayer.shared.generated.resources.sleep_timer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How a section of the menu is laid out. The settings themselves are registered with the feature they belong to; a layout only
 * names the ones to show first. Anything it does not name ends up under "More", so a setting can never drop out of the menu.
 */
internal class SettingsSectionLayout(
    val page: SettingsPageId,
    val groups: List<SettingsSectionGroup>,
    /** Pages that this section takes over completely. */
    val absorbed: Set<SettingsPageId> = emptySet(),
    /** Settings registered on other pages that belong here. */
    val borrowed: Set<String> = emptySet(),
    /** Groups that stay as registered, below "More". */
    val keptGroups: Set<String> = emptySet(),
    /** Groups of other pages that move here as registered. */
    val borrowedGroups: Set<String> = emptySet(),
)

internal class SettingsSectionGroup(
    val title: StringResource,
    vararg val items: String,
)

/** A section that consists of settings registered on other pages. */
private fun borrowingLayout(
    page: SettingsPageId,
    vararg groups: SettingsSectionGroup,
    borrowedGroups: Set<String> = emptySet(),
) = SettingsSectionLayout(
    page = page,
    groups = groups.asList(),
    borrowed = groups.flatMap { it.items.asList() }.toSet(),
    borrowedGroups = borrowedGroups,
)

internal val settingsSectionLayouts =
    listOf(
        // These take settings from the long sections, so they come before them.
        borrowingLayout(
            SettingsPageId.QUEUE,
            SettingsSectionGroup(
                Res.string.queue,
                "persistentQueue",
                "resumeOnOpenMode",
                "addToQueueBeforeUpcoming",
                "preventDuplicates",
                "queueLocked",
            ),
            SettingsSectionGroup(
                Res.string.settings_group_shuffle,
                "legacyShuffle",
                "persistentShuffle",
                "rememberShuffleRepeat",
            ),
            SettingsSectionGroup(Res.string.settings_group_continue, "autoLoadMore", "classicRecommendations"),
            SettingsSectionGroup(Res.string.sleep_timer, "sleepTimerMinutes", "sleepTimerFinishSong", "sleepTimerFadeOut"),
            borrowedGroups = setOf("mix"),
        ),
        borrowingLayout(
            SettingsPageId.SHORTS,
            SettingsSectionGroup(Res.string.settings_group_behavior, "shortsEndAction", "shortsHideHeader"),
            SettingsSectionGroup(Res.string.settings_group_hide, "youtubeHideShorts", "youtubeHideShortsSection"),
        ),
        borrowingLayout(
            SettingsPageId.HISTORY,
            SettingsSectionGroup(
                Res.string.settings_group_listening,
                "pauseListenHistory",
                "historyDuration",
                "historyPlaylists",
                "ytmSync",
                "queueOfflineHistory",
            ),
            SettingsSectionGroup(
                Res.string.settings_group_search,
                "pauseSearchHistory",
                "hideRecentSearches",
                "clearSearchHistory",
            ),
            SettingsSectionGroup(Res.string.settings_group_personal, "blockScreenshots", "sentry", "diagnosticLogging"),
        ),
        borrowingLayout(
            SettingsPageId.BACKUP,
            SettingsSectionGroup(Res.string.automatic_backup, "autoBackupEnabled", "autoBackupFrequency", "backupRestore"),
            SettingsSectionGroup(Res.string.settings_group_transfer, "importPlaylists"),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.APPEARANCE,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.appearance_theme,
                        "themeMode",
                        "materialYou",
                        "themeColor",
                        "paletteStyle",
                        "dynamicTheme",
                    ),
                    SettingsSectionGroup(Res.string.settings_group_size_font, "densityScaleFactor", "fonts", "multilineSongTitles"),
                    SettingsSectionGroup(Res.string.display_settings, "hideHeaderOnScroll", "forceBottomNavBar", "androidRefreshRate"),
                ),
            borrowed = setOf("appLanguage"),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.PLAYER,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.settings_group_look,
                        "playerType",
                        "playerThumbnailStyle",
                        "playerBackground",
                        "roundedPlayButton",
                        "monochromePlayerControls",
                    ),
                    SettingsSectionGroup(Res.string.settings_group_bar, "sliderStyle", "sliderThickness"),
                ),
            absorbed = setOf(SettingsPageId.PLAYER_ARTWORK),
            borrowed = setOf("keepScreenOnMode"),
            keptGroups = setOf("sources"),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.SOUND,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.settings_group_quality,
                        "audioQuality",
                        "audioQualityMobile",
                        "audioNormalization",
                        "loudnessLevel",
                    ),
                    SettingsSectionGroup(
                        Res.string.settings_group_transitions,
                        "crossfadeEnabled",
                        "crossfadeDuration",
                        "crossfadeGapless",
                    ),
                    SettingsSectionGroup(Res.string.equalizer, "equalizerEnabled", "equalizer"),
                    SettingsSectionGroup(
                        Res.string.settings_group_tempo,
                        "playbackSpeed",
                        "playbackPitch",
                        "varispeed",
                        "audioTrackPlaybackParams",
                    ),
                ),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.LYRICS,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.settings_group_look,
                        "lyricsTextSize",
                        "lyricsLineSpacing",
                        "lyricsPosition",
                        "lyricsColor",
                        "lyricsAnimation",
                        "lyricsProgressiveBlur",
                    ),
                    SettingsSectionGroup(
                        Res.string.settings_group_behavior,
                        "lyricsAutoScroll",
                        "lyricsClickToSeek",
                        "showLyricsOnPlayer",
                    ),
                    SettingsSectionGroup(
                        Res.string.settings_group_translation,
                        "translationEnabled",
                        "targetLanguage",
                        "aiTranslation",
                        "showSecondaryLyrics",
                        "romanization",
                    ),
                ),
            borrowed = setOf("translationEnabled", "targetLanguage", "showSecondaryLyrics"),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.LIBRARY,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.settings_group_home,
                        "defaultOpenTab",
                        "homeSections",
                        "showOnlySelectedHomeSections",
                        "voiceSearch",
                    ),
                    SettingsSectionGroup(
                        Res.string.settings_group_hide,
                        "blockAiArtists",
                        "hideExplicit",
                        "hideVideoSongs",
                        "hidePodcasts",
                        "hideShortSongs",
                        "minimumDuration",
                        "hiddenContent",
                    ),
                    SettingsSectionGroup(
                        Res.string.library,
                        "libraryGridColumns",
                        "gridItemSize",
                        "showLiked",
                        "showDownloaded",
                        "statistics",
                    ),
                ),
            borrowed = setOf("defaultOpenTab", "voiceSearch"),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.DATA,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.settings_group_downloads,
                        "autoDownloadOnLike",
                        "autoDownloadSavedCollections",
                        "autoDownloadPlaylistAdditions",
                        "downloadVideosOnlyOnWifi",
                        "downloadLocation",
                        "offlineMode",
                    ),
                    SettingsSectionGroup(
                        Res.string.settings_group_cache,
                        "maxSongCacheSize",
                        "maxImageCacheSize",
                        "animatedArtworkCacheSize",
                        "storage",
                    ),
                ),
            borrowed = setOf("autoDownloadOnLike", "autoDownloadSavedCollections", "autoDownloadPlaylistAdditions", "offlineMode"),
        ),
        SettingsSectionLayout(
            page = SettingsPageId.APPLICATION,
            groups =
                listOf(
                    SettingsSectionGroup(
                        Res.string.settings_updates_title,
                        "checkForUpdates",
                        "autoInstallUpdates",
                        "updateNotifications",
                        "updates",
                    ),
                    SettingsSectionGroup(Res.string.settings_group_links, "supportedLinks"),
                ),
        ),
    )

/** The section that took over a page of the old menu, for links and saved state that still name it. */
internal fun SettingsPageId.currentPage(): SettingsPageId =
    when (this) {
        SettingsPageId.APPEARANCE_NAVIGATION -> SettingsPageId.APPEARANCE
        SettingsPageId.PLAYER_STYLE, SettingsPageId.PLAYER_ARTWORK -> SettingsPageId.PLAYER
        SettingsPageId.MINI_PLAYER_STYLE -> SettingsPageId.MINI_PLAYER
        SettingsPageId.PLAYER_QUEUE, SettingsPageId.PLAYER_MIX -> SettingsPageId.QUEUE
        SettingsPageId.CONTENT, SettingsPageId.CONTENT_HOME -> SettingsPageId.LIBRARY
        SettingsPageId.PRIVACY -> SettingsPageId.HISTORY
        else -> this
    }

@Composable
internal fun SettingsUiRegistry.withSectionLayouts(layouts: List<SettingsSectionLayout> = settingsSectionLayouts): SettingsUiRegistry {
    val more = stringResource(Res.string.settings_group_more)
    val titles = layouts.flatMap { it.groups }.associate { it.title to stringResource(it.title) }
    return layouts.fold(this) { registry, layout -> registry.arranged(layout, titles::getValue, more) }
}

internal fun SettingsUiRegistry.arranged(
    layout: SettingsSectionLayout,
    titleOf: (StringResource) -> String,
    moreTitle: String,
): SettingsUiRegistry {
    val target = get(layout.page) ?: return this
    val sources = listOf(target) + pages.filter { it.id in layout.absorbed }
    val sourceIds = sources.map { it.id }.toSet()
    val kept = sources.flatMap { it.groups }.filter { it.id in layout.keptGroups && it.items.isNotEmpty() }
    val moved = pages.filterNot { it.id in sourceIds }.flatMap { it.groups }.filter { it.id in layout.borrowedGroups }
    val own = sources.flatMap { it.groups }.filterNot { it.id in layout.keptGroups }
    val borrowed =
        pages
            .filterNot { it.id in sourceIds }
            .flatMap { it.groups }
            .map { group -> group.copy(items = group.items.filter { it.id in layout.borrowed }) }
    val pool =
        (own + borrowed).flatMap { group -> group.items.map { if (group.enabled) it else it.copy(enabled = false) } }
    val poolById = pool.associateBy { it.id }
    val placed = layout.groups.flatMap { it.items.asList() }.toSet()
    val groups =
        layout.groups.map { group ->
            SettingsGroupRegistration(group.title.key, titleOf(group.title), items = group.items.mapNotNull(poolById::get))
        } + SettingsGroupRegistration(MORE_SETTINGS_GROUP, moreTitle, items = pool.filterNot { it.id in placed }) + kept + moved
    val section = target.copy(groups = groups.filter { it.items.isNotEmpty() })
    return copy(
        pages =
            pages.filterNot { it.id in layout.absorbed }.map { page ->
                if (page.id == layout.page) {
                    section
                } else {
                    page.copy(groups = page.groups.mapNotNull { it.without(layout) })
                }
            },
    )
}

/** What is left of a group, or null when nothing is. */
private fun SettingsGroupRegistration.without(layout: SettingsSectionLayout): SettingsGroupRegistration? {
    if (id in layout.borrowedGroups) return null
    val left = items.filterNot { it.id in layout.borrowed }
    return if (left.size == items.size) this else copy(items = left).takeIf { left.isNotEmpty() }
}

private const val MORE_SETTINGS_GROUP = "more"
