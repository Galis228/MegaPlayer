package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.appearance_mini_player
import com.megaplayer.shared.generated.resources.appearance_theme
import com.megaplayer.shared.generated.resources.automatic_backup
import com.megaplayer.shared.generated.resources.display_settings
import com.megaplayer.shared.generated.resources.equalizer
import com.megaplayer.shared.generated.resources.library
import com.megaplayer.shared.generated.resources.privacy_diagnostics
import com.megaplayer.shared.generated.resources.queue
import com.megaplayer.shared.generated.resources.settings_group_app
import com.megaplayer.shared.generated.resources.settings_group_bar
import com.megaplayer.shared.generated.resources.settings_group_behavior
import com.megaplayer.shared.generated.resources.settings_group_cache
import com.megaplayer.shared.generated.resources.settings_group_downloads
import com.megaplayer.shared.generated.resources.settings_group_hide
import com.megaplayer.shared.generated.resources.settings_group_history
import com.megaplayer.shared.generated.resources.settings_group_home
import com.megaplayer.shared.generated.resources.settings_group_look
import com.megaplayer.shared.generated.resources.settings_group_more
import com.megaplayer.shared.generated.resources.settings_group_quality
import com.megaplayer.shared.generated.resources.settings_group_size_font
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
)

internal class SettingsSectionGroup(
    val title: StringResource,
    vararg val items: String,
)

internal val settingsSectionLayouts =
    listOf(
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
                    SettingsSectionGroup(
                        Res.string.appearance_mini_player,
                        "playVideosInMiniPlayer",
                        "miniPlayerType",
                        "miniPlayerBackground",
                        "expressiveMiniPlayerCookieArtwork",
                        "showExpressiveMiniPlayerProgress",
                        "expressiveMiniPlayerArtworkPlayback",
                        "showExpressiveMiniPlayerPreviousButton",
                        "showExpressiveMiniPlayerPlayPauseButton",
                        "showExpressiveMiniPlayerNextButton",
                        "showExpressiveMiniPlayerLikeButton",
                        "showExpressiveMiniPlayerPlaylistButton",
                        "showExpressiveMiniPlayerSubscribeButton",
                        "showMiniPlayerLikeButton",
                        "showMiniPlayerPlaylistButton",
                        "showMiniPlayerSubscribeButton",
                    ),
                ),
            absorbed = setOf(SettingsPageId.PLAYER_ARTWORK, SettingsPageId.MINI_PLAYER_STYLE),
            borrowed = setOf("playVideosInMiniPlayer", "keepScreenOnMode"),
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
                        Res.string.queue,
                        "autoLoadMore",
                        "persistentQueue",
                        "resumeOnOpenMode",
                        "preventDuplicates",
                    ),
                    SettingsSectionGroup(Res.string.sleep_timer, "sleepTimerMinutes", "sleepTimerFinishSong", "sleepTimerFadeOut"),
                ),
            keptGroups = setOf("mix"),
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
                        "importPlaylists",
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
                        "downloadVideosOnlyOnWifi",
                        "downloadLocation",
                    ),
                    SettingsSectionGroup(
                        Res.string.settings_group_cache,
                        "maxSongCacheSize",
                        "maxImageCacheSize",
                        "animatedArtworkCacheSize",
                        "storage",
                    ),
                    SettingsSectionGroup(Res.string.automatic_backup, "autoBackupEnabled", "autoBackupFrequency", "backupRestore"),
                    SettingsSectionGroup(
                        Res.string.settings_group_history,
                        "pauseListenHistory",
                        "pauseSearchHistory",
                        "blockScreenshots",
                    ),
                ),
            borrowed = setOf("autoDownloadOnLike", "autoDownloadSavedCollections", "autoDownloadPlaylistAdditions"),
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
                    SettingsSectionGroup(Res.string.settings_group_app, "supportedLinks", "about"),
                    SettingsSectionGroup(Res.string.privacy_diagnostics, "sentry", "diagnosticLogging"),
                ),
        ),
    )

/** The section that took over a page of the old menu, for links and saved state that still name it. */
internal fun SettingsPageId.currentPage(): SettingsPageId =
    when (this) {
        SettingsPageId.APPEARANCE_NAVIGATION -> SettingsPageId.APPEARANCE
        SettingsPageId.PLAYER_STYLE, SettingsPageId.PLAYER_ARTWORK, SettingsPageId.MINI_PLAYER_STYLE -> SettingsPageId.PLAYER
        SettingsPageId.PLAYER_QUEUE, SettingsPageId.PLAYER_MIX -> SettingsPageId.SOUND
        SettingsPageId.CONTENT, SettingsPageId.CONTENT_HOME -> SettingsPageId.LIBRARY
        SettingsPageId.PRIVACY -> SettingsPageId.DATA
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
        } + SettingsGroupRegistration(MORE_SETTINGS_GROUP, moreTitle, items = pool.filterNot { it.id in placed }) + kept
    val section = target.copy(groups = groups.filter { it.items.isNotEmpty() })
    return copy(
        pages =
            pages.filterNot { it.id in layout.absorbed }.map { page ->
                if (page.id == layout.page) {
                    section
                } else {
                    page.copy(groups = page.groups.map { group -> group.copy(items = group.items.filterNot { it.id in layout.borrowed }) })
                }
            },
    )
}

private const val MORE_SETTINGS_GROUP = "more"
