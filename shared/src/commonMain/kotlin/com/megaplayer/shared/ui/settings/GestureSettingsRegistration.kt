package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.appearance_swipe_song_gesture_playlists_description
import com.megaplayer.shared.generated.resources.appearance_swipe_song_gesture_queue_description
import com.megaplayer.shared.generated.resources.gestures_accumulate
import com.megaplayer.shared.generated.resources.gestures_action_download
import com.megaplayer.shared.generated.resources.gestures_action_like
import com.megaplayer.shared.generated.resources.gestures_action_none
import com.megaplayer.shared.generated.resources.gestures_action_play_next
import com.megaplayer.shared.generated.resources.gestures_action_playlist
import com.megaplayer.shared.generated.resources.gestures_action_queue
import com.megaplayer.shared.generated.resources.gestures_artwork_double_tap
import com.megaplayer.shared.generated.resources.gestures_artwork_swipe
import com.megaplayer.shared.generated.resources.gestures_between_sections
import com.megaplayer.shared.generated.resources.gestures_between_tabs
import com.megaplayer.shared.generated.resources.gestures_big_player
import com.megaplayer.shared.generated.resources.gestures_double_tap
import com.megaplayer.shared.generated.resources.gestures_levels
import com.megaplayer.shared.generated.resources.gestures_library_pinch
import com.megaplayer.shared.generated.resources.gestures_mini_dismiss
import com.megaplayer.shared.generated.resources.gestures_mini_expand
import com.megaplayer.shared.generated.resources.gestures_mini_player
import com.megaplayer.shared.generated.resources.gestures_mini_tracks
import com.megaplayer.shared.generated.resources.gestures_music_seek_step
import com.megaplayer.shared.generated.resources.gestures_music_sensitivity
import com.megaplayer.shared.generated.resources.gestures_player_swipe_down
import com.megaplayer.shared.generated.resources.gestures_remove_and_grid
import com.megaplayer.shared.generated.resources.gestures_remove_from_playlist
import com.megaplayer.shared.generated.resources.gestures_remove_from_queue
import com.megaplayer.shared.generated.resources.gestures_reselect
import com.megaplayer.shared.generated.resources.gestures_seconds
import com.megaplayer.shared.generated.resources.gestures_seek_and_speed
import com.megaplayer.shared.generated.resources.gestures_short_videos
import com.megaplayer.shared.generated.resources.gestures_shorts_like
import com.megaplayer.shared.generated.resources.gestures_shorts_speed
import com.megaplayer.shared.generated.resources.gestures_shorts_tap
import com.megaplayer.shared.generated.resources.gestures_song_left
import com.megaplayer.shared.generated.resources.gestures_song_right
import com.megaplayer.shared.generated.resources.gestures_song_swipe
import com.megaplayer.shared.generated.resources.gestures_song_swipes
import com.megaplayer.shared.generated.resources.gestures_song_threshold
import com.megaplayer.shared.generated.resources.gestures_subtitle
import com.megaplayer.shared.generated.resources.gestures_tab_lists
import com.megaplayer.shared.generated.resources.gestures_tab_player
import com.megaplayer.shared.generated.resources.gestures_tab_tabs
import com.megaplayer.shared.generated.resources.gestures_tab_video
import com.megaplayer.shared.generated.resources.gestures_title
import com.megaplayer.shared.generated.resources.gestures_transitions
import com.megaplayer.shared.generated.resources.gestures_video_accumulate_description
import com.megaplayer.shared.generated.resources.gestures_video_brightness
import com.megaplayer.shared.generated.resources.gestures_video_double_tap_pause
import com.megaplayer.shared.generated.resources.gestures_video_double_tap_seek
import com.megaplayer.shared.generated.resources.gestures_video_long_press
import com.megaplayer.shared.generated.resources.gestures_video_long_press_speed
import com.megaplayer.shared.generated.resources.gestures_video_mini_close
import com.megaplayer.shared.generated.resources.gestures_video_mini_expand
import com.megaplayer.shared.generated.resources.gestures_video_pinch
import com.megaplayer.shared.generated.resources.gestures_video_seek_span
import com.megaplayer.shared.generated.resources.gestures_video_seek_step
import com.megaplayer.shared.generated.resources.gestures_video_sensitivity
import com.megaplayer.shared.generated.resources.gestures_video_swap_sides
import com.megaplayer.shared.generated.resources.gestures_video_swipe_down
import com.megaplayer.shared.generated.resources.gestures_video_swipe_seek
import com.megaplayer.shared.generated.resources.gestures_video_swipe_up
import com.megaplayer.shared.generated.resources.gestures_video_volume
import com.megaplayer.shared.generated.resources.gestures_window
import com.megaplayer.shared.generated.resources.percent_symbol
import com.megaplayer.shared.generated.resources.settings_swipe_sensitivity_summary
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SongSwipeAction
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

internal const val VIDEO_GESTURES = "video"
internal const val PLAYER_GESTURES = "player"
internal const val LIST_GESTURES = "list"
internal const val TAB_GESTURES = "tabs"
internal const val SHORTS_GESTURES = "shorts"

@Composable
internal fun SettingsUiRegistryBuilder.registerGestureSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val tabNames =
        listOf(
            SettingsChoice(VIDEO_GESTURES, stringResource(Res.string.gestures_tab_video)),
            SettingsChoice(PLAYER_GESTURES, stringResource(Res.string.gestures_tab_player)),
            SettingsChoice(LIST_GESTURES, stringResource(Res.string.gestures_tab_lists)),
            SettingsChoice(TAB_GESTURES, stringResource(Res.string.gestures_tab_tabs)),
            SettingsChoice(SHORTS_GESTURES, "Shorts"),
        )
    val tabs = remember(tabNames.map { it.label }) { SettingsPageTabs(tabNames) }
    val swipeActions = SongSwipeAction.entries.map { SettingsChoice(it.name, stringResource(it.label)) }
    page(
        id = SettingsPageId.GESTURES,
        title = stringResource(Res.string.gestures_title),
        subtitle = stringResource(Res.string.gestures_subtitle),
        icon = GestureIcons.Hand,
        tone = SettingsTone.PURPLE,
        preview = { modifier -> GesturePreview(tabs, modifier) },
        tabs = tabs,
    ) {
        group("videoDoubleTap", stringResource(Res.string.gestures_double_tap), tab = VIDEO_GESTURES) {
            switch(
                id = "videoGestureDoubleTapSeek",
                title = stringResource(Res.string.gestures_video_double_tap_seek),
                checked = settings.videoGestureDoubleTapSeek,
            ) { settings.videoGestureDoubleTapSeek = it }
            choice(
                id = "videoSeekStepSeconds",
                title = stringResource(Res.string.gestures_video_seek_step),
                choices = listOf(5, 10, 15, 30).map { SettingsChoice(it.toString(), stringResource(Res.string.gestures_seconds, it)) },
                selectedChoiceId = settings.videoSeekStepSeconds.toString(),
                enabled = settings.videoGestureDoubleTapSeek,
            ) { settings.videoSeekStepSeconds = it.toInt() }
            switch(
                id = "videoSeekAccumulate",
                title = stringResource(Res.string.gestures_accumulate),
                description = stringResource(Res.string.gestures_video_accumulate_description),
                checked = settings.videoSeekAccumulate,
                enabled = settings.videoGestureDoubleTapSeek,
            ) { settings.videoSeekAccumulate = it }
            switch(
                id = "videoGestureDoubleTapPause",
                title = stringResource(Res.string.gestures_video_double_tap_pause),
                checked = settings.videoGestureDoubleTapPause,
            ) { settings.videoGestureDoubleTapPause = it }
        }
        group("videoLevels", stringResource(Res.string.gestures_levels), tab = VIDEO_GESTURES) {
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
            ) { settings.videoGestureSwapSides = it }
            inlineSlider(
                id = "videoGestureVerticalSensitivity",
                title = stringResource(Res.string.gestures_video_sensitivity),
                valueLabel = "${settings.videoGestureVerticalSensitivity.roundToInt()}${stringResource(Res.string.percent_symbol)}",
                value = settings.videoGestureVerticalSensitivity,
                defaultValue = settings.defaultValue(settings::videoGestureVerticalSensitivity),
                range = 50f..200f,
                steps = 14,
            ) { settings.videoGestureVerticalSensitivity = it }
        }
        group("videoSeekAndSpeed", stringResource(Res.string.gestures_seek_and_speed), tab = VIDEO_GESTURES) {
            switch(
                id = "videoGestureSwipeSeek",
                title = stringResource(Res.string.gestures_video_swipe_seek),
                checked = settings.videoGestureSwipeSeek,
            ) { settings.videoGestureSwipeSeek = it }
            inlineSlider(
                id = "videoSwipeSeekSpanSeconds",
                title = stringResource(Res.string.gestures_video_seek_span),
                valueLabel = stringResource(Res.string.gestures_seconds, settings.videoSwipeSeekSpanSeconds),
                value = settings.videoSwipeSeekSpanSeconds.toFloat(),
                defaultValue = settings.defaultValue(settings::videoSwipeSeekSpanSeconds).toFloat(),
                range = 30f..300f,
                steps = 26,
                enabled = settings.videoGestureSwipeSeek,
            ) { settings.videoSwipeSeekSpanSeconds = it.roundToInt() }
            switch(
                id = "videoGestureLongPressSpeed",
                title = stringResource(Res.string.gestures_video_long_press),
                checked = settings.videoGestureLongPressSpeed,
            ) { settings.videoGestureLongPressSpeed = it }
            inlineSlider(
                id = "videoLongPressSpeed",
                title = stringResource(Res.string.gestures_video_long_press_speed),
                valueLabel = holdSpeedLabel(settings.videoLongPressSpeed),
                value = settings.videoLongPressSpeed,
                defaultValue = settings.defaultValue(settings::videoLongPressSpeed),
                range = 1.5f..4f,
                steps = 9,
                enabled = settings.videoGestureLongPressSpeed,
            ) { settings.videoLongPressSpeed = it }
        }
        group("videoWindow", stringResource(Res.string.gestures_window), tab = VIDEO_GESTURES) {
            switch(
                id = "videoGestureSwipeDownMinimize",
                title = stringResource(Res.string.gestures_video_swipe_down),
                checked = settings.videoGestureSwipeDownMinimize,
            ) { settings.videoGestureSwipeDownMinimize = it }
            switch(
                id = "videoGestureSwipeUpFullscreen",
                title = stringResource(Res.string.gestures_video_swipe_up),
                checked = settings.videoGestureSwipeUpFullscreen,
            ) { settings.videoGestureSwipeUpFullscreen = it }
            switch(
                id = "videoGesturePinchZoom",
                title = stringResource(Res.string.gestures_video_pinch),
                checked = settings.videoGesturePinchZoom,
            ) { settings.videoGesturePinchZoom = it }
        }
        group("miniPlayerGestures", stringResource(Res.string.gestures_mini_player), tab = PLAYER_GESTURES) {
            switch(
                id = "miniPlayerSwipeTracks",
                title = stringResource(Res.string.gestures_mini_tracks),
                checked = settings.miniPlayerSwipeTracks,
            ) { settings.miniPlayerSwipeTracks = it }
            switch(
                id = "miniPlayerSwipeExpand",
                title = stringResource(Res.string.gestures_mini_expand),
                checked = settings.miniPlayerSwipeExpand,
            ) { settings.miniPlayerSwipeExpand = it }
            switch(
                id = "miniPlayerSwipeDismiss",
                title = stringResource(Res.string.gestures_mini_dismiss),
                checked = settings.miniPlayerSwipeDismiss,
            ) { settings.miniPlayerSwipeDismiss = it }
            switch(
                id = "videoMiniSwipeExpand",
                title = stringResource(Res.string.gestures_video_mini_expand),
                checked = settings.videoMiniSwipeExpand,
            ) { settings.videoMiniSwipeExpand = it }
            switch(
                id = "videoMiniSwipeClose",
                title = stringResource(Res.string.gestures_video_mini_close),
                checked = settings.videoMiniSwipeClose,
            ) { settings.videoMiniSwipeClose = it }
        }
        group("playerGestures", stringResource(Res.string.gestures_big_player), tab = PLAYER_GESTURES) {
            switch(
                id = "swipeThumbnail",
                title = stringResource(Res.string.gestures_artwork_swipe),
                checked = settings.swipeThumbnail,
            ) { settings.swipeThumbnail = it }
            inlineSlider(
                id = "swipeSensitivity",
                title = stringResource(Res.string.gestures_music_sensitivity),
                valueLabel = "${settings.swipeSensitivity.roundToInt()}${stringResource(Res.string.percent_symbol)}",
                value = settings.swipeSensitivity,
                defaultValue = settings.defaultValue(settings::swipeSensitivity),
                range = 0f..100f,
                steps = 99,
                description = stringResource(Res.string.settings_swipe_sensitivity_summary),
            ) { settings.swipeSensitivity = it }
            switch(
                id = "playerGestureDoubleTapSeek",
                title = stringResource(Res.string.gestures_artwork_double_tap),
                checked = settings.playerGestureDoubleTapSeek,
            ) { settings.playerGestureDoubleTapSeek = it }
            inlineSlider(
                id = "seekDurationSeconds",
                title = stringResource(Res.string.gestures_music_seek_step),
                valueLabel = stringResource(Res.string.gestures_seconds, settings.seekDurationSeconds),
                value = settings.seekDurationSeconds.toFloat(),
                defaultValue = settings.defaultValue(settings::seekDurationSeconds).toFloat(),
                range = 5f..30f,
                steps = 4,
                enabled = settings.playerGestureDoubleTapSeek,
            ) { settings.seekDurationSeconds = it.roundToInt() }
            switch(
                id = "seekExtraSeconds",
                title = stringResource(Res.string.gestures_accumulate),
                checked = settings.seekExtraSeconds,
                enabled = settings.playerGestureDoubleTapSeek,
            ) { settings.seekExtraSeconds = it }
            switch(
                id = "playerGestureSwipeDownCollapse",
                title = stringResource(Res.string.gestures_player_swipe_down),
                checked = settings.playerGestureSwipeDownCollapse,
            ) { settings.playerGestureSwipeDownCollapse = it }
        }
        group("songSwipe", stringResource(Res.string.gestures_song_swipe), tab = LIST_GESTURES) {
            switch(
                id = "swipeToSong",
                title = stringResource(Res.string.gestures_song_swipes),
                checked = settings.swipeToSong,
            ) { settings.swipeToSong = it }
            choice(
                id = "songSwipeRightAction",
                title = stringResource(Res.string.gestures_song_right),
                choices = swipeActions,
                selectedChoiceId = settings.songSwipeRightAction.name,
                enabled = settings.swipeToSong,
            ) { settings.songSwipeRightAction = SongSwipeAction.valueOf(it) }
            choice(
                id = "songSwipeLeftAction",
                title = stringResource(Res.string.gestures_song_left),
                choices = swipeActions,
                selectedChoiceId = settings.songSwipeLeftAction.name,
                enabled = settings.swipeToSong,
            ) { settings.songSwipeLeftAction = SongSwipeAction.valueOf(it) }
            inlineSlider(
                id = "songSwipeThresholdDp",
                title = stringResource(Res.string.gestures_song_threshold),
                valueLabel = "${settings.songSwipeThresholdDp} dp",
                value = settings.songSwipeThresholdDp.toFloat(),
                defaultValue = settings.defaultValue(settings::songSwipeThresholdDp).toFloat(),
                range = 40f..120f,
                steps = 19,
                enabled = settings.swipeToSong,
            ) { settings.songSwipeThresholdDp = it.roundToInt() }
        }
        group("removeAndGrid", stringResource(Res.string.gestures_remove_and_grid), tab = LIST_GESTURES) {
            switch(
                id = "swipeToRemoveSong",
                title = stringResource(Res.string.gestures_remove_from_playlist),
                description = stringResource(Res.string.appearance_swipe_song_gesture_playlists_description),
                checked = settings.swipeToRemoveSong,
            ) { settings.swipeToRemoveSong = it }
            switch(
                id = "swipeToRemoveFromQueue",
                title = stringResource(Res.string.gestures_remove_from_queue),
                description = stringResource(Res.string.appearance_swipe_song_gesture_queue_description),
                checked = settings.swipeToRemoveFromQueue,
            ) { settings.swipeToRemoveFromQueue = it }
            switch(
                id = "libraryPinchEnabled",
                title = stringResource(Res.string.gestures_library_pinch),
                checked = settings.libraryPinchEnabled,
            ) { settings.libraryPinchEnabled = it }
        }
        group("tabGestures", stringResource(Res.string.gestures_transitions), tab = TAB_GESTURES) {
            switch(
                id = "swipeBetweenTabs",
                title = stringResource(Res.string.gestures_between_tabs),
                checked = settings.swipeBetweenTabs,
            ) { settings.swipeBetweenTabs = it }
            switch(
                id = "swipeBetweenSections",
                title = stringResource(Res.string.gestures_between_sections),
                checked = settings.swipeBetweenSections,
            ) { settings.swipeBetweenSections = it }
            switch(
                id = "tabReselectScrollTop",
                title = stringResource(Res.string.gestures_reselect),
                checked = settings.tabReselectScrollTop,
            ) { settings.tabReselectScrollTop = it }
        }
        group("shortsGestures", stringResource(Res.string.gestures_short_videos), tab = SHORTS_GESTURES) {
            switch(
                id = "shortsTapPause",
                title = stringResource(Res.string.gestures_shorts_tap),
                checked = settings.shortsTapPause,
            ) { settings.shortsTapPause = it }
            switch(
                id = "shortsDoubleTapLike",
                title = stringResource(Res.string.gestures_shorts_like),
                checked = settings.shortsDoubleTapLike,
            ) { settings.shortsDoubleTapLike = it }
            switch(
                id = "shortsLongPressSpeed",
                title = stringResource(Res.string.gestures_shorts_speed),
                checked = settings.shortsLongPressSpeed,
            ) { settings.shortsLongPressSpeed = it }
        }
    }
}

internal val SongSwipeAction.label: StringResource
    get() =
        when (this) {
            SongSwipeAction.NONE -> Res.string.gestures_action_none
            SongSwipeAction.PLAY_NEXT -> Res.string.gestures_action_play_next
            SongSwipeAction.QUEUE -> Res.string.gestures_action_queue
            SongSwipeAction.LIKE -> Res.string.gestures_action_like
            SongSwipeAction.DOWNLOAD -> Res.string.gestures_action_download
            SongSwipeAction.PLAYLIST -> Res.string.gestures_action_playlist
        }

/** 2×, 1.25× */
internal fun holdSpeedLabel(speed: Float): String = speed.toString().removeSuffix(".0") + "×"
