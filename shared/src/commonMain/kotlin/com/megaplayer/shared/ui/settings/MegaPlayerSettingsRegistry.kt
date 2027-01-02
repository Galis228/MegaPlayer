/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun rememberMegaPlayerSettingsRegistry(
    host: SharedSettingsHost,
    @Suppress("UNUSED_PARAMETER") settingsRevision: Int,
): SettingsUiRegistry {
    val builder = SettingsUiRegistryBuilder()
    builder.registerAppearanceSettings(host)
    builder.registerAnimationSettings(host)
    builder.registerPlaybackSettings(host)
    builder.registerGestureSettings(host)
    builder.registerVideoSettings(host)
    builder.registerVideoButtonSettings(host)
    builder.registerVideoLevelSettings(host)
    builder.registerMiniPlayerSettings(host)
    builder.registerSponsorBlockSettings(host)
    builder.registerNotificationSettings(host)
    builder.registerCaptionSettings(host)
    builder.registerContentSettings(host)
    builder.registerLyricsSettings(host)
    builder.registerPrivacySettings(host)
    builder.registerApplicationSettings(host)
    builder.registerSectionPages()

    @Composable
    fun customPage(
        id: SettingsPageId,
        title: String,
        subtitle: String?,
        icon: ImageVector,
        tone: SettingsTone,
    ) {
        if (id in host.availablePages) {
            val labels =
                when (id) {
                    SettingsPageId.STORAGE -> {
                        buildList {
                            addAll(
                                listOf(
                                    Res.string.downloads,
                                    Res.string.download_location,
                                    Res.string.clear_all_downloads,
                                    Res.string.song_cache,
                                    Res.string.max_song_cache_size,
                                    Res.string.clear_song_cache,
                                    Res.string.image_cache,
                                    Res.string.max_image_cache_size,
                                    Res.string.clear_image_cache,
                                ),
                            )
                            if (host.platform != SettingsPlatform.ANDROID) {
                                add(Res.string.enable_song_cache)
                            }
                            if (host.platform == SettingsPlatform.ANDROID) {
                                addAll(
                                    listOf(
                                        Res.string.song_cache_location,
                                        Res.string.song_cache_directory,
                                    ),
                                )
                            }
                            if (host.platform == SettingsPlatform.ANDROID) {
                                addAll(
                                    listOf(
                                        Res.string.change_folder,
                                        Res.string.clear_music_video_cache,
                                        Res.string.animated_artwork_cache,
                                        Res.string.max_animated_artwork_cache_size,
                                        Res.string.clear_animated_artwork_cache,
                                    ),
                                )
                            }
                        }
                    }

                    SettingsPageId.BACKUP_RESTORE -> {
                        listOf(
                            Res.string.action_backup,
                            Res.string.action_restore,
                            Res.string.playlist_imports_title,
                            Res.string.import_provider_spotify,
                            Res.string.import_provider_apple_music,
                            Res.string.import_provider_deezer,
                            Res.string.import_provider_tidal,
                            Res.string.import_provider_amazon,
                            Res.string.import_provider_youtube,
                        )
                    }

                    SettingsPageId.UPDATES -> {
                        listOf(
                            Res.string.updates_nightly_builds,
                            Res.string.updates_install_method,
                            Res.string.updates_changelogs,
                            Res.string.updates_check,
                        )
                    }

                    SettingsPageId.EQUALIZER -> {
                        listOf(
                            Res.string.metroeq_presets,
                            Res.string.metroeq_profiles,
                            Res.string.equalizer_create_custom,
                            Res.string.import_profile,
                            Res.string.eq_wizard,
                            Res.string.import_from_file,
                        )
                    }

                    SettingsPageId.DEVTOOLS -> {
                        buildList {
                            if (host.platform != SettingsPlatform.IOS) {
                                addAll(
                                    listOf(
                                        Res.string.crash_logs,
                                    ),
                                )
                            }
                            addAll(
                                listOf(
                                    Res.string.devtools_playback_client,
                                    Res.string.devtools_playback_client_automatic,
                                    Res.string.devtools_playback_client_sabr_first,
                                ),
                            )
                            if (host.platform == SettingsPlatform.ANDROID) {
                                addAll(
                                    listOf(
                                        Res.string.devtools_playback_benchmark_title,
                                        Res.string.devtools_playback_direct_clients,
                                        Res.string.devtools_playback_sabr_clients,
                                    ),
                                )
                            }
                        }
                    }

                    SettingsPageId.ABOUT -> {
                        listOf(
                            Res.string.updates_changelog_preview,
                            Res.string.brand_github,
                            Res.string.credits_license_name,
                        )
                    }

                    else -> {
                        emptyList()
                    }
                }
            builder.customPage(id, title, subtitle, icon, tone, labels.map { stringResource(it) })
        }
    }

    customPage(
        SettingsPageId.EQUALIZER,
        stringResource(Res.string.metroeq),
        stringResource(Res.string.settings_equalizer_overview),
        MegaPlayerIcons.Outlined.BarChart,
        SettingsTone.PURPLE,
    )
    customPage(
        SettingsPageId.STORAGE,
        stringResource(Res.string.storage),
        host.storageSummary,
        MegaPlayerIcons.Outlined.Storage,
        SettingsTone.GOLD,
    )
    customPage(
        SettingsPageId.BACKUP_RESTORE,
        stringResource(Res.string.backup_restore_title),
        stringResource(Res.string.settings_backup_restore_description),
        MegaPlayerIcons.Outlined.SettingsBackupRestore,
        SettingsTone.GOLD,
    )
    customPage(
        SettingsPageId.UPDATES,
        stringResource(Res.string.settings_updates_title),
        settingsPageSubtitle(stringResource(Res.string.settings_updates_overview), host.updateSummary),
        MegaPlayerIcons.Outlined.Update,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.DEVTOOLS,
        stringResource(Res.string.devtools_title),
        stringResource(Res.string.settings_devtools_overview),
        MegaPlayerIcons.Outlined.Settings,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.ABOUT,
        stringResource(Res.string.settings_about_title),
        stringResource(Res.string.settings_about_summary),
        MegaPlayerIcons.Outlined.Info,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.UPDATE_DETAILS,
        stringResource(Res.string.updates_title),
        stringResource(Res.string.settings_release_overview),
        MegaPlayerIcons.Outlined.Update,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.PLAYBACK_BENCHMARK,
        stringResource(Res.string.devtools_playback_benchmark_title),
        stringResource(Res.string.devtools_playback_benchmark_description),
        MegaPlayerIcons.Outlined.Settings,
        SettingsTone.NEUTRAL,
    )
    customPage(
        SettingsPageId.SUPPORTED_LINKS,
        stringResource(Res.string.settings_open_supported_links_title),
        stringResource(Res.string.settings_supported_links_overview),
        MegaPlayerIcons.Outlined.AddLink,
        SettingsTone.BLUE,
    )

    val sections =
        listOf(
            Res.string.settings_root_general to
                listOf(SettingsPageId.APPEARANCE, SettingsPageId.ANIMATIONS, SettingsPageId.LIBRARY, SettingsPageId.GESTURES),
            Res.string.settings_start_section_music to
                listOf(
                    SettingsPageId.PLAYER,
                    SettingsPageId.MINI_PLAYER,
                    SettingsPageId.SOUND,
                    SettingsPageId.QUEUE,
                    SettingsPageId.LYRICS,
                ),
            Res.string.settings_root_video to
                listOf(
                    SettingsPageId.VIDEO,
                    SettingsPageId.VIDEO_BUTTONS,
                    SettingsPageId.VIDEO_LEVELS,
                    SettingsPageId.CAPTIONS,
                    SettingsPageId.SHORTS,
                    SettingsPageId.SPONSOR_BLOCK,
                    SettingsPageId.NOTIFICATIONS,
                ),
            Res.string.settings_root_data to
                listOf(
                    SettingsPageId.DATA,
                    SettingsPageId.HISTORY,
                    SettingsPageId.BACKUP,
                    SettingsPageId.APPLICATION,
                    SettingsPageId.ABOUT,
                ),
        ).map { (title, pages) -> stringResource(title) to pages }
    val registry = builder.build()
    return registry
        .copy(rootGroups = sections.map { (title, group) -> SettingsRootGroupRegistration(title, group.filter { registry[it] != null }) })
        .withSectionLayouts()
        .withSectionSummaries()
        .withSearchSynonyms()
}
