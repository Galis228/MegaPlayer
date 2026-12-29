@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.settings.AnimationStrength
import com.megaplayer.shared.settings.ReduceMotionMode
import com.megaplayer.shared.settings.Settings
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private fun SettingsUiRegistry.item(
    page: SettingsPageId,
    id: String,
): SettingsItemRegistration? = get(page)?.groups?.firstNotNullOfOrNull { group -> group.items.firstOrNull { it.id == id } }

private fun SettingsUiRegistry.selectedLabel(
    page: SettingsPageId,
    id: String,
): String =
    item(page, id)
        ?.let { choice -> choice.choices.firstOrNull { it.id == choice.selectedChoiceId }?.label }
        .orEmpty()

/** One line under a section of the menu that says what is chosen in it now. */
@Composable
internal fun SettingsUiRegistry.sectionSummary(page: SettingsPageId): String? {
    val settings = Settings.shared
    return when (page) {
        SettingsPageId.APPEARANCE -> {
            stringResource(
                Res.string.settings_summary_appearance,
                selectedLabel(page, "themeMode"),
                selectedLabel(page, "paletteStyle").lowercase(),
            )
        }

        SettingsPageId.ANIMATIONS -> {
            if (settings.reduceMotionMode == ReduceMotionMode.ALWAYS) {
                stringResource(Res.string.settings_summary_motion_reduced)
            } else {
                val strength =
                    when (settings.animationStrength) {
                        AnimationStrength.CALM -> Res.string.settings_summary_strength_calm
                        AnimationStrength.STANDARD -> Res.string.settings_summary_strength_standard
                        AnimationStrength.EXPRESSIVE -> Res.string.settings_summary_strength_expressive
                        AnimationStrength.EXTRA -> Res.string.settings_summary_strength_extra
                    }
                stringResource(
                    Res.string.settings_summary_animations,
                    stringResource(strength),
                    ((settings.animationSpeed * 100).roundToInt() / 100f).toString(),
                )
            }
        }

        SettingsPageId.PLAYER -> {
            stringResource(
                Res.string.settings_summary_player,
                selectedLabel(page, "playerType"),
                selectedLabel(page, "sliderStyle").lowercase(),
            )
        }

        SettingsPageId.GESTURES -> {
            stringResource(
                Res.string.settings_summary_gestures,
                settings.enabledGestureCount(),
                settings.seekDurationSeconds,
            )
        }

        SettingsPageId.SOUND -> {
            val quality = selectedLabel(page, "audioQuality")
            if (settings.crossfadeEnabled) {
                stringResource(Res.string.settings_summary_sound_crossfade, quality, settings.crossfadeDuration.roundToInt())
            } else {
                stringResource(Res.string.settings_summary_sound, quality)
            }
        }

        SettingsPageId.VIDEO -> {
            val quality =
                settings.videoQualityWifi.takeIf { it > 0 }?.let { "${it}p" }
                    ?: stringResource(Res.string.audio_quality_auto).lowercase()
            stringResource(
                if (item(page, "youtubeSponsorBlock")?.checked == true) {
                    Res.string.settings_summary_video_skip_on
                } else {
                    Res.string.settings_summary_video_skip_off
                },
                quality,
            )
        }

        SettingsPageId.CAPTIONS -> {
            if (settings.captionsDefaultOn) {
                stringResource(Res.string.settings_summary_captions_on, (settings.captionsTextScale * 100).roundToInt(), "%")
            } else {
                stringResource(Res.string.settings_summary_captions_off)
            }
        }

        SettingsPageId.LYRICS -> {
            stringResource(
                if (settings.lyricsAiTranslationEnabled) {
                    Res.string.settings_summary_lyrics_translated
                } else {
                    Res.string.settings_summary_lyrics
                },
                settings.lyricsTextSize.roundToInt(),
            )
        }

        SettingsPageId.LIBRARY -> {
            stringResource(Res.string.settings_summary_library, selectedLabel(page, "defaultOpenTab"))
        }

        SettingsPageId.DATA -> {
            stringResource(Res.string.settings_summary_data)
        }

        SettingsPageId.APPLICATION -> {
            stringResource(Res.string.settings_summary_application)
        }

        else -> {
            null
        }
    }
}

private fun Settings.enabledGestureCount(): Int =
    listOf(
        videoGestureDoubleTapSeek,
        videoGestureDoubleTapPause,
        videoGestureBrightness,
        videoGestureVolume,
        videoGestureSwipeSeek,
        videoGestureLongPressSpeed,
        videoGestureSwipeDownMinimize,
        videoGestureSwipeUpFullscreen,
        videoGesturePinchZoom,
        videoMiniSwipeExpand,
        videoMiniSwipeClose,
        miniPlayerSwipeTracks,
        miniPlayerSwipeExpand,
        miniPlayerSwipeDismiss,
        playerGestureDoubleTapSeek,
        playerGestureSwipeDownCollapse,
        swipeThumbnail,
        swipeToSong,
        swipeToRemoveSong,
        swipeToRemoveFromQueue,
        libraryPinchEnabled,
        swipeBetweenTabs,
        swipeBetweenSections,
        tabReselectScrollTop,
        shortsTapPause,
        shortsDoubleTapLike,
        shortsLongPressSpeed,
    ).count { it }

@Composable
internal fun SettingsUiRegistry.withSectionSummaries(): SettingsUiRegistry =
    copy(pages = pages.map { page -> sectionSummary(page.id)?.let { page.copy(subtitle = it) } ?: page })
