@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.equalizer.EqualizerProfiles
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.settings.AutoBackupFrequency
import com.megaplayer.shared.settings.GridItemSize
import com.megaplayer.shared.settings.MobileAudioQuality
import com.megaplayer.shared.settings.OfflineMode
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.rememberFileSizeFormatter
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsGroupRegistryBuilder.soundExtras(host: SharedSettingsHost) {
    val settings = Settings.shared
    val mobileChoices =
        listOf(
            SettingsChoice(MobileAudioQuality.SAME.name, stringResource(Res.string.settings_quality_same_as_wifi)),
            SettingsChoice(MobileAudioQuality.LOW.name, stringResource(Res.string.audio_quality_low)),
            SettingsChoice(MobileAudioQuality.AUTO.name, stringResource(Res.string.audio_quality_auto)),
            SettingsChoice(MobileAudioQuality.HIGH.name, stringResource(Res.string.audio_quality_high)),
        )
    choice(
        id = "audioQualityMobile",
        title = stringResource(Res.string.settings_audio_quality_mobile),
        description = stringResource(Res.string.settings_audio_quality_mobile_description),
        choices = mobileChoices,
        selectedChoiceId = settings.audioQualityMobile.name,
    ) {
        settings.audioQualityMobile = MobileAudioQuality.valueOf(it)
        host.onSettingChanged(SettingsChangeEffect.AUDIO, null)
    }
    if (host.isAudioProcessingAvailable) {
        switch(
            id = "equalizerEnabled",
            title = stringResource(Res.string.settings_equalizer_enabled),
            checked = settings.equalizerEnabled,
        ) { EqualizerProfiles.setEnabled(it) }
    }
    val minutes = settings.sleepTimerDefaults.durationMinutes
    inlineSlider(
        id = "sleepTimerMinutes",
        title = stringResource(Res.string.settings_sleep_timer_duration),
        valueLabel = pluralStringResource(Res.plurals.minutes, minutes, minutes),
        value = minutes.toFloat().coerceIn(5f, 120f),
        defaultValue = settings.defaultValue(settings::sleepTimerDefaultMinutes).toFloat(),
        range = 5f..120f,
        steps = 22,
    ) { settings.sleepTimerDefaultMinutes = it.roundToInt() }
    switch(
        id = "sleepTimerFinishSong",
        title = stringResource(Res.string.sleep_timer_finish_song),
        description = stringResource(Res.string.sleep_timer_finish_song_description),
        checked = settings.sleepTimerDefaultFinishCurrentSong,
    ) { settings.sleepTimerDefaultFinishCurrentSong = it }
    switch(
        id = "sleepTimerFadeOut",
        title = stringResource(Res.string.sleep_timer_fade),
        description = stringResource(Res.string.sleep_timer_fade_description),
        checked = settings.sleepTimerDefaultFadeOut,
    ) { settings.sleepTimerDefaultFadeOut = it }
    tempoSlider("playbackSpeed", stringResource(Res.string.playback_speed), settings.playbackSpeed) { speed ->
        settings.playbackSpeed = speed
        host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_SPEED, speed)
        if (settings.varispeed) {
            settings.playbackPitch = speed
            host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_PITCH, speed)
        }
    }
    tempoSlider(
        id = "playbackPitch",
        title = stringResource(Res.string.playback_pitch),
        value = settings.playbackPitch,
        enabled = !settings.varispeed,
    ) { pitch ->
        settings.playbackPitch = pitch
        host.onFloatSettingChanged(SettingsChangeEffect.PLAYBACK_PITCH, pitch)
    }
    switch(
        id = "queueLocked",
        title = stringResource(Res.string.settings_queue_lock),
        description = stringResource(Res.string.settings_queue_lock_description),
        checked = settings.isQueueLocked,
    ) { settings.isQueueLocked = it }
    choice(
        id = "offlineMode",
        title = stringResource(Res.string.offline_mode),
        choices =
            listOf(
                SettingsChoice(OfflineMode.OFF.name, stringResource(Res.string.offline_mode_off)),
                SettingsChoice(OfflineMode.WIFI_ONLY.name, stringResource(Res.string.offline_mode_wifi_only)),
                SettingsChoice(OfflineMode.NO_INTERNET.name, stringResource(Res.string.offline_mode_no_internet)),
            ),
        selectedChoiceId = settings.offlineMode.name,
    ) { settings.offlineMode = OfflineMode.valueOf(it) }
}

@Composable
private fun SettingsGroupRegistryBuilder.tempoSlider(
    id: String,
    title: String,
    value: Float,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) = inlineSlider(
    id = id,
    title = title,
    valueLabel = stringResource(Res.string.playback_speed_value, ((value * 100).roundToInt() / 100f).toString()),
    value = value.coerceIn(0.5f, 2f),
    defaultValue = 1f,
    range = 0.5f..2f,
    steps = 29,
    enabled = enabled,
) { onValueChange((it * 20).roundToInt() / 20f) }

@Composable
internal fun SettingsGroupRegistryBuilder.libraryExtras(host: SharedSettingsHost) {
    val settings = Settings.shared
    if (host.homeSections.isNotEmpty()) {
        custom(
            id = "homeSections",
            title = stringResource(Res.string.settings_home_sections),
            searchTerms = host.homeSections.map { it.title },
        ) { onSettingValueChanged ->
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(Res.string.settings_home_sections), style = MaterialTheme.typography.bodyLarge)
                SettingsToggleChips(
                    choices = host.homeSections.map { SettingsChoice(it.id, it.title) },
                    selectedIds =
                        host.homeSections
                            .filter { it.visible }
                            .map { it.id }
                            .toSet(),
                ) { id, visible ->
                    host.homeSections.firstOrNull { it.id == id }?.let { host.onHomeSectionVisibilityChanged(it.preferenceKey, visible) }
                    onSettingValueChanged()
                }
            }
        }
    }
    navigation(
        id = "hiddenContent",
        title = stringResource(Res.string.settings_hidden_content),
        description = stringResource(Res.string.settings_hidden_content_description),
        destination = SettingsPageId.HIDDEN_CONTENT,
    )
    val columns = settings.libraryGridColumns
    inlineSlider(
        id = "libraryGridColumns",
        title = stringResource(Res.string.settings_library_columns),
        valueLabel = columns.toString(),
        value = columns.toFloat(),
        defaultValue = DEFAULT_LIBRARY_COLUMNS.toFloat(),
        range = 2f..5f,
        steps = 2,
    ) { settings.libraryGridColumns = it.roundToInt() }
    choice(
        id = "gridItemSize",
        title = stringResource(Res.string.settings_grid_item_size),
        choices =
            listOf(
                SettingsChoice(GridItemSize.BIG.name, stringResource(Res.string.big)),
                SettingsChoice(GridItemSize.SMALL.name, stringResource(Res.string.small)),
            ),
        selectedChoiceId = settings.gridItemSize.name,
    ) {
        settings.gridItemSize = GridItemSize.valueOf(it)
        // A size chosen here replaces the one set by pinching the grid.
        settings.libraryPinchColumns = 0
    }
    host.onOpenPlaylistImport?.let { open ->
        action(
            id = "importPlaylists",
            title = stringResource(Res.string.settings_import_playlists),
            description = stringResource(Res.string.settings_import_playlists_description),
            onClick = open,
        )
    }
    host.onOpenStatistics?.let { open ->
        action(id = "statistics", title = stringResource(Res.string.statistics), onClick = open)
    }
    switch(
        id = "playlistEditLock",
        title = stringResource(Res.string.settings_playlist_lock),
        description = stringResource(Res.string.settings_playlist_lock_description),
        checked = settings.playlistEditLock,
    ) { settings.playlistEditLock = it }
}

@Composable
internal fun SettingsGroupRegistryBuilder.dataExtras(host: SharedSettingsHost) {
    val settings = Settings.shared
    host.downloadSettings?.invoke(this)
    if (SettingsPageId.STORAGE in host.availablePages) {
        val formatFileSize = rememberFileSizeFormatter()
        val off = stringResource(Res.string.offline_mode_off)
        val unlimited = stringResource(Res.string.unlimited)

        fun limit(megabytes: Int): String =
            when {
                megabytes < 0 -> unlimited
                megabytes == 0 -> off
                else -> formatFileSize(megabytes * BYTES_PER_MEGABYTE)
            }
        // Each of these needs the sizes on disk or a folder permission, so the storage page changes them.
        listOf(
            Triple(
                "downloadLocation",
                Res.string.download_location,
                stringResource(
                    when (settings.downloadLocation) {
                        "SHARED_MEDIA" -> Res.string.song_cache_location_shared_media
                        "CUSTOM" -> Res.string.song_cache_location_custom
                        else -> Res.string.song_cache_location_internal
                    },
                ),
            ),
            Triple("maxSongCacheSize", Res.string.settings_song_cache_limit, limit(settings.maxSongCacheSize)),
            Triple("maxImageCacheSize", Res.string.settings_image_cache_limit, limit(settings.maxImageCacheSize)),
            Triple(
                "animatedArtworkCacheSize",
                Res.string.settings_animated_cache_limit,
                limit(settings.animatedArtworkCacheSize),
            ),
        ).forEach { (id, title, value) ->
            navigation(id, stringResource(title), SettingsPageId.STORAGE, valueLabel = value)
        }
        navigation(
            id = "storage",
            title = stringResource(Res.string.settings_clear_cache),
            destination = SettingsPageId.STORAGE,
            description = host.storageSummary,
        )
    }
    if (SettingsPageId.BACKUP_RESTORE in host.availablePages) {
        switch(
            id = "autoBackupEnabled",
            title = stringResource(Res.string.automatic_backup),
            description = stringResource(Res.string.automatic_backup_description),
            checked = settings.autoBackupEnabled,
        ) { settings.autoBackupEnabled = it }
        choice(
            id = "autoBackupFrequency",
            title = stringResource(Res.string.automatic_backup_frequency),
            description = stringResource(Res.string.automatic_backup_location),
            choices =
                AutoBackupFrequency.entries.map { frequency ->
                    SettingsChoice(
                        frequency.name,
                        stringResource(
                            when (frequency) {
                                AutoBackupFrequency.DAILY -> Res.string.automatic_backup_daily
                                AutoBackupFrequency.WEEKLY -> Res.string.automatic_backup_weekly
                                AutoBackupFrequency.MONTHLY -> Res.string.automatic_backup_monthly
                            },
                        ),
                    )
                },
            selectedChoiceId = AutoBackupFrequency.fromSetting(settings.autoBackupFrequency).name,
            enabled = settings.autoBackupEnabled,
        ) { settings.autoBackupFrequency = it }
        navigation(
            id = "backupRestore",
            title = stringResource(Res.string.backup_restore_title),
            destination = SettingsPageId.BACKUP_RESTORE,
            description = stringResource(Res.string.settings_backup_restore_description),
        )
    }
    switch(
        id = "ytmSync",
        title = stringResource(Res.string.settings_history_sync),
        description = stringResource(Res.string.settings_history_sync_description),
        checked = settings.ytmSync,
        enabled = !settings.pauseListenHistory,
    ) { settings.ytmSync = it }
}

@Composable
internal fun SettingsUiRegistryBuilder.registerApplicationSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    page(
        id = SettingsPageId.APPLICATION,
        title = stringResource(Res.string.settings_section_application),
        icon = MegaPlayerIcons.Outlined.Info,
        tone = SettingsTone.NEUTRAL,
    ) {
        group("application", "") {
            host.updateSettings?.invoke(this)
            listOf(
                Triple("updates", SettingsPageId.UPDATES, Res.string.settings_updates_check_now) to host.updateSummary,
                Triple("supportedLinks", SettingsPageId.SUPPORTED_LINKS, Res.string.settings_open_youtube_links) to
                    stringResource(Res.string.settings_supported_links_overview),
                Triple("about", SettingsPageId.ABOUT, Res.string.settings_about_title) to
                    stringResource(Res.string.settings_about_summary),
                Triple("androidAuto", SettingsPageId.ANDROID_AUTO, Res.string.android_auto_title) to
                    stringResource(Res.string.settings_android_auto_overview),
                Triple("devtools", SettingsPageId.DEVTOOLS, Res.string.devtools_title) to
                    stringResource(Res.string.settings_devtools_overview),
            ).forEach { (link, description) ->
                val (id, destination, title) = link
                if (destination in host.availablePages) navigation(id, stringResource(title), destination, description)
            }
        }
        if (host.crashReportingAvailable || host.platform != SettingsPlatform.ANDROID || host.privacyDiagnosticActions.isNotEmpty()) {
            group("diagnostics", stringResource(Res.string.privacy_diagnostics)) {
                if (host.crashReportingAvailable) {
                    switch(
                        id = "sentry",
                        title = stringResource(Res.string.sentry_reporting),
                        description = stringResource(Res.string.sentry_reporting_desc),
                        checked = settings.sentryEnabled,
                    ) {
                        host.onSettingChanged(SettingsChangeEffect.SENTRY, it)
                    }
                }
                if (host.platform != SettingsPlatform.ANDROID) {
                    switch(
                        id = "diagnosticLogging",
                        title = stringResource(Res.string.settings_diagnostic_logging),
                        description = stringResource(Res.string.settings_diagnostic_logging_description),
                        checked = settings.enableLogging,
                    ) {
                        settings.enableLogging = it
                        host.onSettingChanged(SettingsChangeEffect.LOGGING, it)
                    }
                }
                host.privacyDiagnosticActions.forEach { item ->
                    action(item.id, item.title, item.description, enabled = item.enabled, onClick = item.onClick)
                }
            }
        }
    }
}

internal const val DEFAULT_LIBRARY_COLUMNS = 3
private const val BYTES_PER_MEGABYTE = 1024L * 1024L
