@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

/** Other words people use for a setting, space-separated in the resources. */
private val itemSynonyms =
    mapOf(
        "themeMode" to Res.string.settings_search_theme,
        "materialYou" to Res.string.settings_search_colors,
        "themeColor" to Res.string.settings_search_colors,
        "paletteStyle" to Res.string.settings_search_colors,
        "dynamicTheme" to Res.string.settings_search_colors,
        "fonts" to Res.string.settings_search_fonts,
        "densityScaleFactor" to Res.string.settings_search_density,
        "androidRefreshRate" to Res.string.settings_search_refresh_rate,
        "hideHeaderOnScroll" to Res.string.settings_search_header,
        "appIcon" to Res.string.settings_search_icon,
        "appLanguage" to Res.string.settings_search_language,
        "contentLanguage" to Res.string.settings_search_language,
        "enableHapticFeedback" to Res.string.settings_search_haptics,
        "animationSpeed" to Res.string.settings_search_animation,
        "motionPreset" to Res.string.settings_search_animation,
        "reduceMotionMode" to Res.string.settings_search_animation,
        "playerType" to Res.string.settings_search_player_look,
        "playerBackground" to Res.string.settings_search_player_look,
        "sliderStyle" to Res.string.settings_search_slider,
        "sliderThickness" to Res.string.settings_search_slider,
        "playVideosInMiniPlayer" to Res.string.settings_search_mini_player,
        "keepScreenOnMode" to Res.string.settings_search_screen_on,
        "videoGestureBrightness" to Res.string.settings_search_brightness,
        "videoGestureVolume" to Res.string.settings_search_volume,
        "videoLevelZoneWidthPercent" to Res.string.settings_search_video_levels,
        "videoLevelHudSize" to Res.string.settings_search_video_levels,
        "videoSeekStepSeconds" to Res.string.settings_search_seek,
        "seekDurationSeconds" to Res.string.settings_search_seek,
        "audioQuality" to Res.string.settings_search_quality,
        "audioQualityMobile" to Res.string.settings_search_quality,
        "audioNormalization" to Res.string.settings_search_volume,
        "crossfadeEnabled" to Res.string.settings_search_crossfade,
        "crossfadeGapless" to Res.string.settings_search_crossfade,
        "equalizer" to Res.string.settings_search_equalizer,
        "sleepTimerMinutes" to Res.string.settings_search_sleep,
        "playbackSpeed" to Res.string.settings_search_speed,
        "offlineMode" to Res.string.settings_search_offline,
        "youtubeSponsorBlock" to Res.string.settings_search_ads,
        "sponsorBlockEnabled" to Res.string.settings_search_ads,
        "captionsTextScale" to Res.string.settings_search_captions,
        "captionsDefaultOn" to Res.string.settings_search_captions,
        "translationEnabled" to Res.string.settings_search_translation,
        "hideExplicit" to Res.string.settings_search_explicit,
        "blockAiArtists" to Res.string.settings_search_ai_artists,
        "hiddenContent" to Res.string.settings_search_blocked,
        "importPlaylists" to Res.string.settings_search_import,
        "statistics" to Res.string.settings_search_statistics,
        "maxSongCacheSize" to Res.string.settings_search_cache,
        "storage" to Res.string.settings_search_cache,
        "downloadLocation" to Res.string.settings_search_downloads,
        "autoDownloadOnLike" to Res.string.settings_search_downloads,
        "downloadVideosOnlyOnWifi" to Res.string.settings_search_downloads,
        "autoBackupEnabled" to Res.string.settings_search_backup,
        "backupRestore" to Res.string.settings_search_backup,
        "pauseListenHistory" to Res.string.settings_search_private,
        "blockScreenshots" to Res.string.settings_search_private,
        "checkForUpdates" to Res.string.settings_search_updates,
        "updates" to Res.string.settings_search_updates,
    )

private val pageSynonyms =
    mapOf(
        SettingsPageId.ABOUT to Res.string.settings_search_about,
        SettingsPageId.ANIMATIONS to Res.string.settings_search_animation,
        SettingsPageId.GESTURES to Res.string.settings_search_gestures,
        SettingsPageId.VIDEO to Res.string.settings_search_video,
        SettingsPageId.VIDEO_BUTTONS to Res.string.settings_search_video_buttons,
        SettingsPageId.VIDEO_LEVELS to Res.string.settings_search_video_levels,
        SettingsPageId.SPONSOR_BLOCK to Res.string.settings_search_ads,
        SettingsPageId.NOTIFICATIONS to Res.string.settings_search_notifications,
        SettingsPageId.MINI_PLAYER to Res.string.settings_search_mini_player,
        SettingsPageId.CAPTIONS to Res.string.settings_search_captions,
        SettingsPageId.LYRICS to Res.string.settings_search_lyrics,
        SettingsPageId.EQUALIZER to Res.string.settings_search_equalizer,
    )

@Composable
internal fun SettingsUiRegistry.withSearchSynonyms(): SettingsUiRegistry {
    val words = (itemSynonyms.values + pageSynonyms.values).toSet().associateWith { stringResource(it) }
    return copy(
        pages =
            pages.map { page ->
                page.copy(
                    searchTerms = page.searchTerms + listOfNotNull(pageSynonyms[page.id]?.let(words::get)),
                    groups =
                        page.groups.map { group ->
                            group.copy(
                                items =
                                    group.items.map { item ->
                                        val terms = itemSynonyms[item.id]?.let(words::get)
                                        if (terms == null) item else item.copy(searchTerms = item.searchTerms + terms)
                                    },
                            )
                        },
                )
            },
    )
}
