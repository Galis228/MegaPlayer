package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.gestures_levels
import com.megaplayer.shared.generated.resources.gestures_video_brightness
import com.megaplayer.shared.generated.resources.gestures_video_sensitivity
import com.megaplayer.shared.generated.resources.gestures_video_swap_sides
import com.megaplayer.shared.generated.resources.gestures_video_volume
import com.megaplayer.shared.generated.resources.percent_symbol
import com.megaplayer.shared.generated.resources.settings_captions_background_opacity
import com.megaplayer.shared.generated.resources.video_levels_gestures
import com.megaplayer.shared.generated.resources.video_levels_hud
import com.megaplayer.shared.generated.resources.video_levels_hud_bar
import com.megaplayer.shared.generated.resources.video_levels_hud_center
import com.megaplayer.shared.generated.resources.video_levels_hud_edge
import com.megaplayer.shared.generated.resources.video_levels_hud_large
import com.megaplayer.shared.generated.resources.video_levels_hud_medium
import com.megaplayer.shared.generated.resources.video_levels_hud_number
import com.megaplayer.shared.generated.resources.video_levels_hud_place
import com.megaplayer.shared.generated.resources.video_levels_hud_size
import com.megaplayer.shared.generated.resources.video_levels_hud_small
import com.megaplayer.shared.generated.resources.video_levels_hud_style
import com.megaplayer.shared.generated.resources.video_levels_hud_top
import com.megaplayer.shared.generated.resources.video_levels_subtitle
import com.megaplayer.shared.generated.resources.video_levels_zone_height
import com.megaplayer.shared.generated.resources.video_levels_zone_width
import com.megaplayer.shared.generated.resources.video_levels_zone_width_description
import com.megaplayer.shared.generated.resources.video_levels_zones
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VideoLevelHudPlace
import com.megaplayer.shared.settings.VideoLevelHudSize
import com.megaplayer.shared.settings.VideoLevelHudStyle
import com.megaplayer.shared.settings.VideoLevelZoneHeights
import com.megaplayer.shared.settings.VideoLevelZoneWidths
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Brightness and volume over a video: where a finger changes them and what is shown meanwhile. */
@Composable
internal fun SettingsUiRegistryBuilder.registerVideoLevelSettings(
    @Suppress("UNUSED_PARAMETER") host: SharedSettingsHost,
) {
    val settings = Settings.shared
    val percent = stringResource(Res.string.percent_symbol)
    page(
        id = SettingsPageId.VIDEO_LEVELS,
        title = stringResource(Res.string.gestures_levels),
        subtitle = stringResource(Res.string.video_levels_subtitle),
        icon = GestureIcons.Sun,
        tone = SettingsTone.GOLD,
        preview = { modifier -> VideoLevelsPreview(modifier) },
    ) {
        val anyLevel = settings.videoGestureBrightness || settings.videoGestureVolume
        group("videoLevels", stringResource(Res.string.video_levels_gestures)) {
            switch(
                id = "videoGestureBrightness",
                title = stringResource(Res.string.gestures_video_brightness),
                checked = settings.videoGestureBrightness,
            ) { settings.videoGestureBrightness = it }
            switch(
                id = "videoGestureVolume",
                title = stringResource(Res.string.gestures_video_volume),
                checked = settings.videoGestureVolume,
            ) { settings.videoGestureVolume = it }
            switch(
                id = "videoGestureSwapSides",
                title = stringResource(Res.string.gestures_video_swap_sides),
                checked = settings.videoGestureSwapSides,
                enabled = anyLevel,
            ) { settings.videoGestureSwapSides = it }
            inlineSlider(
                id = "videoGestureVerticalSensitivity",
                title = stringResource(Res.string.gestures_video_sensitivity),
                valueLabel = "${settings.videoGestureVerticalSensitivity.roundToInt()}$percent",
                value = settings.videoGestureVerticalSensitivity,
                defaultValue = settings.defaultValue(settings::videoGestureVerticalSensitivity),
                range = 50f..200f,
                steps = 14,
                enabled = anyLevel,
            ) { settings.videoGestureVerticalSensitivity = it }
        }
        group("videoLevelZones", stringResource(Res.string.video_levels_zones), enabled = anyLevel) {
            inlineSlider(
                id = "videoLevelZoneWidthPercent",
                title = stringResource(Res.string.video_levels_zone_width),
                description = stringResource(Res.string.video_levels_zone_width_description),
                valueLabel = "${settings.videoLevelZoneWidthPercent}$percent",
                value = settings.videoLevelZoneWidthPercent.toFloat(),
                defaultValue = settings.defaultValue(settings::videoLevelZoneWidthPercent).toFloat(),
                range = VideoLevelZoneWidths.first.toFloat()..VideoLevelZoneWidths.last.toFloat(),
                steps = (VideoLevelZoneWidths.last - VideoLevelZoneWidths.first) / ZONE_STEP - 1,
                enabled = anyLevel,
            ) { settings.videoLevelZoneWidthPercent = it.roundToInt() }
            inlineSlider(
                id = "videoLevelZoneHeightPercent",
                title = stringResource(Res.string.video_levels_zone_height),
                valueLabel = "${settings.videoLevelZoneHeightPercent}$percent",
                value = settings.videoLevelZoneHeightPercent.toFloat(),
                defaultValue = settings.defaultValue(settings::videoLevelZoneHeightPercent).toFloat(),
                range = VideoLevelZoneHeights.first.toFloat()..VideoLevelZoneHeights.last.toFloat(),
                steps = (VideoLevelZoneHeights.last - VideoLevelZoneHeights.first) / ZONE_STEP - 1,
                enabled = anyLevel,
            ) { settings.videoLevelZoneHeightPercent = it.roundToInt() }
        }
        group("videoLevelHud", stringResource(Res.string.video_levels_hud), enabled = anyLevel) {
            choice(
                id = "videoLevelHudSize",
                title = stringResource(Res.string.video_levels_hud_size),
                choices = VideoLevelHudSize.entries.map { SettingsChoice(it.name, stringResource(it.label)) },
                selectedChoiceId = settings.videoLevelHudSize.name,
            ) { settings.videoLevelHudSize = VideoLevelHudSize.valueOf(it) }
            choice(
                id = "videoLevelHudPlace",
                title = stringResource(Res.string.video_levels_hud_place),
                choices = VideoLevelHudPlace.entries.map { SettingsChoice(it.name, stringResource(it.label)) },
                selectedChoiceId = settings.videoLevelHudPlace.name,
            ) { settings.videoLevelHudPlace = VideoLevelHudPlace.valueOf(it) }
            choice(
                id = "videoLevelHudStyle",
                title = stringResource(Res.string.video_levels_hud_style),
                choices = VideoLevelHudStyle.entries.map { SettingsChoice(it.name, stringResource(it.label)) },
                selectedChoiceId = settings.videoLevelHudStyle.name,
            ) { settings.videoLevelHudStyle = VideoLevelHudStyle.valueOf(it) }
            inlineSlider(
                id = "videoLevelHudOpacity",
                title = stringResource(Res.string.settings_captions_background_opacity),
                valueLabel = "${settings.videoLevelHudOpacity}$percent",
                value = settings.videoLevelHudOpacity.toFloat(),
                defaultValue = settings.defaultValue(settings::videoLevelHudOpacity).toFloat(),
                range = 0f..100f,
                steps = 19,
                enabled = anyLevel,
            ) { settings.videoLevelHudOpacity = it.roundToInt() }
        }
    }
}

private val VideoLevelHudSize.label: StringResource
    get() =
        when (this) {
            VideoLevelHudSize.SMALL -> Res.string.video_levels_hud_small
            VideoLevelHudSize.MEDIUM -> Res.string.video_levels_hud_medium
            VideoLevelHudSize.LARGE -> Res.string.video_levels_hud_large
        }

private val VideoLevelHudPlace.label: StringResource
    get() =
        when (this) {
            VideoLevelHudPlace.TOP -> Res.string.video_levels_hud_top
            VideoLevelHudPlace.EDGE -> Res.string.video_levels_hud_edge
            VideoLevelHudPlace.CENTER -> Res.string.video_levels_hud_center
        }

private val VideoLevelHudStyle.label: StringResource
    get() =
        when (this) {
            VideoLevelHudStyle.BAR -> Res.string.video_levels_hud_bar
            VideoLevelHudStyle.NUMBER -> Res.string.video_levels_hud_number
        }
