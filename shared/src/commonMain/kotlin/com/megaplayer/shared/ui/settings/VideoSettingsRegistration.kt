@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.ShortsEndAction
import com.megaplayer.shared.settings.StartSection
import com.megaplayer.shared.settings.VideoRepeatMode
import com.megaplayer.shared.settings.VideoResizeMode
import com.megaplayer.shared.settings.YouTubeStartTab
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsUiRegistryBuilder.registerVideoSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    page(
        id = SettingsPageId.VIDEO,
        title = stringResource(Res.string.settings_video_title),
        subtitle = stringResource(Res.string.settings_video_subtitle),
        icon = MegaPlayerIcons.Outlined.SmartDisplay,
        tone = SettingsTone.ORANGE,
        searchTerms = listOf("Shorts", "YouTube"),
        preview = { VideoSettingsPreview(it) },
    ) {
        group("videoQuality", stringResource(Res.string.settings_video_group_quality)) {
            qualityChoice(
                id = "videoQualityWifi",
                title = stringResource(Res.string.settings_video_quality_wifi),
                automatic = stringResource(Res.string.audio_quality_auto),
                heights = listOf(2160, 1440, 1080, 720, 480),
                selected = settings.videoQualityWifi,
            ) { settings.videoQualityWifi = it }
            qualityChoice(
                id = "videoQualityMobile",
                title = stringResource(Res.string.settings_video_quality_mobile),
                automatic = stringResource(Res.string.settings_video_quality_auto_mobile),
                heights = listOf(1080, 720, 480, 360, 240),
                selected = settings.videoQualityMobile,
                description = stringResource(Res.string.settings_video_quality_mobile_desc),
            ) { settings.videoQualityMobile = it }
        }
        group("videoWatching", stringResource(Res.string.settings_video_group_watching)) {
            switch(
                id = "videoAutoplayNext",
                title = stringResource(Res.string.settings_video_autoplay),
                checked = settings.videoAutoplayNext,
            ) { settings.videoAutoplayNext = it }
            valueChoice(
                id = "videoNextCountdownSeconds",
                title = stringResource(Res.string.settings_video_countdown),
                description = stringResource(Res.string.settings_video_countdown_desc),
                choices =
                    listOf(SettingsChoice("0", stringResource(Res.string.settings_video_countdown_off))) +
                        listOf(
                            5,
                            10,
                        ).map { SettingsChoice(it.toString(), stringResource(Res.string.settings_seconds_short, it.toString())) },
                selected = settings.videoNextCountdownSeconds.toString(),
                enabled = settings.videoAutoplayNext,
            ) { settings.videoNextCountdownSeconds = it.toInt() }
            inlineSlider(
                id = "videoDefaultSpeed",
                title = stringResource(Res.string.settings_video_speed),
                valueLabel = speedLabel(settings.videoDefaultSpeed),
                value = settings.videoDefaultSpeed,
                defaultValue = settings.defaultValue(settings::videoDefaultSpeed),
                range = 0.25f..3f,
                steps = 10,
            ) { settings.videoDefaultSpeed = (it * 4).roundToInt() / 4f }
            switch(
                id = "videoRememberSpeed",
                title = stringResource(Res.string.settings_video_remember_speed),
                checked = settings.videoRememberSpeed,
            ) { settings.videoRememberSpeed = it }
            switch(
                id = "videoResume",
                title = stringResource(Res.string.settings_video_resume),
                checked = settings.videoResume,
            ) { settings.videoResume = it }
            valueChoice(
                id = "videoResizeMode",
                title = stringResource(Res.string.settings_video_resize),
                description = stringResource(Res.string.settings_video_resize_desc),
                choices =
                    listOf(
                        SettingsChoice(VideoResizeMode.FIT.name, stringResource(Res.string.settings_video_resize_fit)),
                        SettingsChoice(VideoResizeMode.ZOOM.name, stringResource(Res.string.settings_video_resize_zoom)),
                        SettingsChoice(VideoResizeMode.FILL.name, stringResource(Res.string.settings_video_resize_fill)),
                    ),
                selected = settings.videoResizeMode.name,
            ) { settings.videoResizeMode = VideoResizeMode.valueOf(it) }
            inlineSlider(
                id = "videoControlsTimeoutMs",
                title = stringResource(Res.string.settings_video_controls_timeout),
                valueLabel = stringResource(Res.string.settings_seconds_short, tenths(settings.videoControlsTimeoutMs)),
                value = settings.videoControlsTimeoutMs.toFloat(),
                defaultValue = settings.defaultValue(settings::videoControlsTimeoutMs).toFloat(),
                range = 1_500f..10_000f,
                steps = 16,
            ) { settings.videoControlsTimeoutMs = (it / 500).roundToInt() * 500 }
            switch(
                id = "videoAutoPip",
                title = stringResource(Res.string.settings_video_auto_pip),
                description = stringResource(Res.string.settings_video_auto_pip_desc),
                checked = settings.videoAutoPip,
            ) { settings.videoAutoPip = it }
            switch(
                id = "videoBackgroundPlay",
                title = stringResource(Res.string.settings_video_background),
                description = stringResource(Res.string.settings_video_background_desc),
                checked = settings.videoBackgroundPlay,
            ) { settings.videoBackgroundPlay = it }
        }
        group("videoShorts", "Shorts") {
            switch(
                id = "youtubeHideShorts",
                title = stringResource(Res.string.settings_shorts_hide_feed),
                checked = settings.youtubeHideShorts,
            ) { settings.youtubeHideShorts = it }
            switch(
                id = "youtubeHideShortsSection",
                title = stringResource(Res.string.settings_shorts_hide_section),
                checked = settings.youtubeHideShortsSection,
            ) { settings.youtubeHideShortsSection = it }
            switch(
                id = "shortsHideHeader",
                title = stringResource(Res.string.settings_shorts_hide_header),
                description = stringResource(Res.string.settings_shorts_hide_header_desc),
                checked = settings.shortsHideHeader,
            ) { settings.shortsHideHeader = it }
            valueChoice(
                id = "shortsEndAction",
                title = stringResource(Res.string.settings_shorts_end),
                choices =
                    listOf(
                        SettingsChoice(ShortsEndAction.LOOP.name, stringResource(Res.string.settings_shorts_end_loop)),
                        SettingsChoice(ShortsEndAction.NEXT.name, stringResource(Res.string.settings_shorts_end_next)),
                        SettingsChoice(ShortsEndAction.STOP.name, stringResource(Res.string.settings_shorts_end_stop)),
                    ),
                selected = settings.shortsEndAction.name,
            ) { settings.shortsEndAction = ShortsEndAction.valueOf(it) }
        }
        group("videoStart", stringResource(Res.string.settings_video_group_start)) {
            val shortsHidden = settings.youtubeHideShortsSection
            valueChoice(
                id = "startSection",
                title = stringResource(Res.string.settings_start_section),
                choices =
                    listOfNotNull(
                        SettingsChoice(StartSection.LAST.name, stringResource(Res.string.settings_start_section_last)),
                        SettingsChoice(StartSection.MUSIC.name, stringResource(Res.string.settings_start_section_music)),
                        SettingsChoice(StartSection.YOUTUBE.name, "YouTube"),
                        SettingsChoice(StartSection.SHORTS.name, "Shorts").takeIf { !shortsHidden },
                    ),
                // Without its section the app opens YouTube instead.
                selected =
                    settings.startSection
                        .takeUnless {
                            shortsHidden && it == StartSection.SHORTS
                        }?.name ?: StartSection.YOUTUBE.name,
            ) { settings.startSection = StartSection.valueOf(it) }
            valueChoice(
                id = "youtubeStartTab",
                title = stringResource(Res.string.settings_youtube_start_tab),
                choices =
                    listOf(
                        SettingsChoice(YouTubeStartTab.HOME.name, stringResource(Res.string.home)),
                        SettingsChoice(YouTubeStartTab.SUBSCRIPTIONS.name, stringResource(Res.string.shortcut_subscriptions)),
                        SettingsChoice(YouTubeStartTab.YOU.name, stringResource(Res.string.settings_youtube_tab_you)),
                    ),
                selected = settings.youtubeStartTab.name,
            ) { settings.youtubeStartTab = YouTubeStartTab.valueOf(it) }
            switch(
                id = "youtubeShowComments",
                title = stringResource(Res.string.settings_youtube_comments),
                checked = settings.youtubeShowComments,
            ) { settings.youtubeShowComments = it }
        }
        group("videoMore", stringResource(Res.string.settings_video_group_more)) {
            valueChoice(
                id = "videoRepeatMode",
                title = stringResource(Res.string.settings_video_repeat),
                choices =
                    listOf(
                        SettingsChoice(VideoRepeatMode.OFF.name, stringResource(Res.string.settings_video_repeat_off)),
                        SettingsChoice(VideoRepeatMode.ONE.name, stringResource(Res.string.settings_video_repeat_one)),
                        SettingsChoice(VideoRepeatMode.ALL.name, stringResource(Res.string.settings_video_repeat_all)),
                    ),
                selected = settings.videoRepeatMode.name,
            ) { settings.videoRepeatMode = VideoRepeatMode.valueOf(it) }
            switch(
                id = "videoSeekPreviews",
                title = stringResource(Res.string.settings_video_seek_previews),
                description = stringResource(Res.string.settings_video_seek_previews_desc),
                checked = settings.videoSeekPreviews,
            ) { settings.videoSeekPreviews = it }
            valueChoice(
                id = "videoLibrarySort",
                title = stringResource(Res.string.settings_video_library_sort),
                choices =
                    listOf(
                        SettingsChoice("Date", stringResource(Res.string.settings_video_sort_date)),
                        SettingsChoice("Name", stringResource(Res.string.settings_video_sort_name)),
                        SettingsChoice("Size", stringResource(Res.string.settings_video_sort_size)),
                        SettingsChoice("Length", stringResource(Res.string.settings_video_sort_length)),
                    ),
                selected = settings.videoLibrarySort,
            ) { settings.videoLibrarySort = it }
        }
    }
}

private fun SettingsGroupRegistryBuilder.qualityChoice(
    id: String,
    title: String,
    automatic: String,
    heights: List<Int>,
    selected: Int,
    description: String? = null,
    onSelected: (Int) -> Unit,
) {
    // The menu of the player offers whatever a video has, so the saved height may be another one.
    val shown = if (selected <= 0 || selected in heights) heights else (heights + selected).sortedDescending()
    valueChoice(
        id = id,
        title = title,
        description = description,
        choices = listOf(SettingsChoice("0", automatic)) + shown.map { SettingsChoice(it.toString(), "${it}p") },
        selected = selected.coerceAtLeast(0).toString(),
    ) { onSelected(it.toInt()) }
}

internal fun speedLabel(speed: Float): String = (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "×"
