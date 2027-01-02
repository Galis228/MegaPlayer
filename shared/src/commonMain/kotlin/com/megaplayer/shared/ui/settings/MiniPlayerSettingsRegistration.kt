package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.action_like
import com.megaplayer.shared.generated.resources.add_to_playlist
import com.megaplayer.shared.generated.resources.appearance_mini_player
import com.megaplayer.shared.generated.resources.appearance_mini_player_type
import com.megaplayer.shared.generated.resources.appearance_play_videos_in_mini_player
import com.megaplayer.shared.generated.resources.appearance_play_videos_in_mini_player_desc
import com.megaplayer.shared.generated.resources.blurred_artwork
import com.megaplayer.shared.generated.resources.gestures_mini_dismiss
import com.megaplayer.shared.generated.resources.gestures_mini_expand
import com.megaplayer.shared.generated.resources.gestures_mini_tracks
import com.megaplayer.shared.generated.resources.gestures_section_music
import com.megaplayer.shared.generated.resources.gestures_tab_video
import com.megaplayer.shared.generated.resources.gestures_title
import com.megaplayer.shared.generated.resources.gestures_video_mini_close
import com.megaplayer.shared.generated.resources.gestures_video_mini_expand
import com.megaplayer.shared.generated.resources.gradient
import com.megaplayer.shared.generated.resources.mini_player_artwork_playback
import com.megaplayer.shared.generated.resources.mini_player_buttons_footer
import com.megaplayer.shared.generated.resources.mini_player_buttons_group
import com.megaplayer.shared.generated.resources.mini_player_cookie_artwork
import com.megaplayer.shared.generated.resources.mini_player_corner
import com.megaplayer.shared.generated.resources.mini_player_cover_group
import com.megaplayer.shared.generated.resources.mini_player_desktop_card
import com.megaplayer.shared.generated.resources.mini_player_desktop_group
import com.megaplayer.shared.generated.resources.mini_player_desktop_panel
import com.megaplayer.shared.generated.resources.mini_player_height
import com.megaplayer.shared.generated.resources.mini_player_look_group
import com.megaplayer.shared.generated.resources.mini_player_margin
import com.megaplayer.shared.generated.resources.mini_player_opacity
import com.megaplayer.shared.generated.resources.mini_player_page_subtitle
import com.megaplayer.shared.generated.resources.mini_player_progress
import com.megaplayer.shared.generated.resources.mini_player_progress_background
import com.megaplayer.shared.generated.resources.mini_player_progress_bottom
import com.megaplayer.shared.generated.resources.mini_player_progress_none
import com.megaplayer.shared.generated.resources.mini_player_progress_top
import com.megaplayer.shared.generated.resources.mini_player_size_group
import com.megaplayer.shared.generated.resources.mini_player_video_prerequisite
import com.megaplayer.shared.generated.resources.move_down
import com.megaplayer.shared.generated.resources.move_up
import com.megaplayer.shared.generated.resources.player_background_style
import com.megaplayer.shared.generated.resources.solid_black
import com.megaplayer.shared.generated.resources.subscribe
import com.megaplayer.shared.generated.resources.themed
import com.megaplayer.shared.settings.MiniPlayerBackground
import com.megaplayer.shared.settings.MiniPlayerButton
import com.megaplayer.shared.settings.MiniPlayerCorners
import com.megaplayer.shared.settings.MiniPlayerHeights
import com.megaplayer.shared.settings.MiniPlayerMargins
import com.megaplayer.shared.settings.MiniPlayerOpacities
import com.megaplayer.shared.settings.MiniPlayerProgress
import com.megaplayer.shared.settings.MiniPlayerType
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.musicMiniButtonOrder
import com.megaplayer.shared.settings.showMusicMiniButton
import com.megaplayer.shared.settings.showVideoMiniButton
import com.megaplayer.shared.settings.showsMusicMiniButton
import com.megaplayer.shared.settings.showsVideoMiniButton
import com.megaplayer.shared.settings.videoMiniButtonOrder
import com.megaplayer.shared.ui.components.ExpressiveSwitch
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.icon
import com.megaplayer.shared.ui.components.label
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.LocalUseDesktopUi
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.reflect.KMutableProperty0

private const val MUSIC_MINI_PLAYER = "music"
internal const val VIDEO_MINI_PLAYER = "video"

/** Both mini players: the one of music and the one of a video. */
@Composable
internal fun SettingsUiRegistryBuilder.registerMiniPlayerSettings(
    @Suppress("UNUSED_PARAMETER") host: SharedSettingsHost,
) {
    val settings = Settings.shared
    val tabNames =
        listOf(
            SettingsChoice(MUSIC_MINI_PLAYER, stringResource(Res.string.gestures_section_music)),
            SettingsChoice(VIDEO_MINI_PLAYER, stringResource(Res.string.gestures_tab_video)),
        )
    val tabs = remember(tabNames.map { it.label }) { SettingsPageTabs(tabNames) }
    page(
        id = SettingsPageId.MINI_PLAYER,
        title = stringResource(Res.string.appearance_mini_player),
        subtitle = stringResource(Res.string.mini_player_page_subtitle),
        icon = MegaPlayerIcons.Outlined.PlayArrow,
        tone = SettingsTone.ROSE,
        preview = { modifier -> MiniPlayerSettingsPreview(tabs, modifier) },
        tabs = tabs,
    ) {
        group("miniPlayerSize", stringResource(Res.string.mini_player_size_group), tab = MUSIC_MINI_PLAYER) {
            sizes(settings::miniPlayerHeightDp, settings::miniPlayerCornerDp, settings::miniPlayerMarginDp)
        }
        group("miniPlayerLook", stringResource(Res.string.mini_player_look_group), tab = MUSIC_MINI_PLAYER) {
            look(
                "miniPlayerBackground",
                settings::miniPlayerBackgroundStyle,
                settings::miniPlayerOpacityPercent,
                settings::miniPlayerProgress,
            )
        }
        group("miniPlayerCover", stringResource(Res.string.mini_player_cover_group), tab = MUSIC_MINI_PLAYER) {
            switch(
                id = "expressiveMiniPlayerCookieArtwork",
                title = stringResource(Res.string.mini_player_cookie_artwork),
                checked = settings.expressiveMiniPlayerCookieArtwork,
            ) { settings.expressiveMiniPlayerCookieArtwork = it }
            switch(
                id = "expressiveMiniPlayerArtworkPlayback",
                title = stringResource(Res.string.mini_player_artwork_playback),
                checked = settings.expressiveMiniPlayerArtworkPlayback,
            ) { settings.expressiveMiniPlayerArtworkPlayback = it }
            switch(
                id = "playVideosInMiniPlayer",
                title = stringResource(Res.string.appearance_play_videos_in_mini_player),
                description =
                    stringResource(
                        if (settings.musicVideoPlaybackEnabled) {
                            Res.string.appearance_play_videos_in_mini_player_desc
                        } else {
                            Res.string.mini_player_video_prerequisite
                        },
                    ),
                enabled = settings.musicVideoPlaybackEnabled,
                checked = settings.playVideosInMiniPlayer,
            ) { settings.playVideosInMiniPlayer = it }
        }
        val buttonsTitle = stringResource(Res.string.mini_player_buttons_group)
        val buttonsFooter = stringResource(Res.string.mini_player_buttons_footer)
        group("miniPlayerButtons", buttonsTitle, footer = buttonsFooter, tab = MUSIC_MINI_PLAYER) {
            custom("miniPlayerButtons", buttonsTitle) {
                MiniPlayerButtonList(
                    order = settings.musicMiniButtonOrder(),
                    shown = { settings.showsMusicMiniButton(it) },
                    onOrder = { settings.miniPlayerButtonOrder = it.saved() },
                    onShow = { button, visible -> settings.showMusicMiniButton(button, visible) },
                )
            }
        }
        group("miniPlayerGestures", stringResource(Res.string.gestures_title), tab = MUSIC_MINI_PLAYER) {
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
        }
        // Only a car or a phone with a mouse has the wide panel.
        if (LocalUseDesktopUi.current) {
            group("miniPlayerDesktop", stringResource(Res.string.mini_player_desktop_group), tab = MUSIC_MINI_PLAYER) { desktopPanel() }
        }

        group("videoMiniSize", stringResource(Res.string.mini_player_size_group), tab = VIDEO_MINI_PLAYER) {
            sizes(settings::videoMiniHeightDp, settings::videoMiniCornerDp, settings::videoMiniMarginDp)
        }
        group("videoMiniLook", stringResource(Res.string.mini_player_look_group), tab = VIDEO_MINI_PLAYER) {
            look(
                "videoMiniBackground",
                settings::videoMiniBackgroundStyle,
                settings::videoMiniOpacityPercent,
                settings::videoMiniProgress,
            )
        }
        group("videoMiniButtons", buttonsTitle, footer = buttonsFooter, tab = VIDEO_MINI_PLAYER) {
            custom("videoMiniButtons", buttonsTitle) {
                MiniPlayerButtonList(
                    order = settings.videoMiniButtonOrder(),
                    shown = { settings.showsVideoMiniButton(it) },
                    onOrder = { settings.videoMiniButtonOrder = it.saved() },
                    onShow = { button, visible -> settings.showVideoMiniButton(button, visible) },
                )
            }
        }
        group("videoMiniGestures", stringResource(Res.string.gestures_title), tab = VIDEO_MINI_PLAYER) {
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
    }
}

private fun List<MiniPlayerButton>.saved(): String = joinToString(",") { it.name }

@Composable
private fun SettingsGroupRegistryBuilder.sizes(
    height: KMutableProperty0<Int>,
    corner: KMutableProperty0<Int>,
    margin: KMutableProperty0<Int>,
) {
    slider(height, stringResource(Res.string.mini_player_height), MiniPlayerHeights, step = 4, unit = " dp")
    slider(corner, stringResource(Res.string.mini_player_corner), MiniPlayerCorners, step = 2, unit = " dp")
    slider(margin, stringResource(Res.string.mini_player_margin), MiniPlayerMargins, step = 2, unit = " dp")
}

@Composable
private fun SettingsGroupRegistryBuilder.look(
    backgroundId: String,
    background: KMutableProperty0<String>,
    opacity: KMutableProperty0<Int>,
    progress: KMutableProperty0<MiniPlayerProgress>,
) {
    val backgrounds =
        listOf(
            SettingsChoice(MiniPlayerBackground.DEFAULT.name, stringResource(Res.string.themed)),
            SettingsChoice(MiniPlayerBackground.BLURRED_ARTWORK.name, stringResource(Res.string.blurred_artwork)),
            SettingsChoice(MiniPlayerBackground.GRADIENT.name, stringResource(Res.string.gradient)),
            SettingsChoice(MiniPlayerBackground.SOLID_BLACK.name, stringResource(Res.string.solid_black)),
        )
    val chosen = MiniPlayerBackground.of(background.get()).name
    choice(
        id = backgroundId,
        title = stringResource(Res.string.player_background_style),
        valueLabel = backgrounds.first { it.id == chosen }.label,
        choices = backgrounds,
        selectedChoiceId = chosen,
    ) { background.set(it) }
    slider(opacity, stringResource(Res.string.mini_player_opacity), MiniPlayerOpacities, step = 5, unit = "%")
    val lines =
        listOf(
            SettingsChoice(MiniPlayerProgress.NONE.name, stringResource(Res.string.mini_player_progress_none)),
            SettingsChoice(MiniPlayerProgress.BOTTOM.name, stringResource(Res.string.mini_player_progress_bottom)),
            SettingsChoice(MiniPlayerProgress.TOP.name, stringResource(Res.string.mini_player_progress_top)),
            SettingsChoice(MiniPlayerProgress.BACKGROUND.name, stringResource(Res.string.mini_player_progress_background)),
        )
    choice(
        id = progress.name,
        title = stringResource(Res.string.mini_player_progress),
        valueLabel = lines.first { it.id == progress.get().name }.label,
        choices = lines,
        selectedChoiceId = progress.get().name,
    ) { progress.set(MiniPlayerProgress.valueOf(it)) }
}

private fun SettingsGroupRegistryBuilder.slider(
    property: KMutableProperty0<Int>,
    title: String,
    range: IntRange,
    step: Int,
    unit: String,
) {
    val value = property.get().coerceIn(range)
    inlineSlider(
        id = property.name,
        title = title,
        valueLabel = "$value$unit",
        value = value.toFloat(),
        defaultValue = Settings.shared.defaultValue(property).toFloat(),
        range = range.first.toFloat()..range.last.toFloat(),
        steps = (range.last - range.first) / step - 1,
    ) { property.set(it.roundToInt()) }
}

@Composable
private fun SettingsGroupRegistryBuilder.desktopPanel() {
    val settings = Settings.shared
    val types =
        listOf(
            SettingsChoice(MiniPlayerType.EXPRESSIVE.name, stringResource(Res.string.mini_player_desktop_card)),
            SettingsChoice(MiniPlayerType.VINTAGE.name, stringResource(Res.string.mini_player_desktop_panel)),
        )
    val panel = settings.miniPlayerType == MiniPlayerType.VINTAGE
    val chosen = if (panel) types.last() else types.first()
    choice(
        id = "miniPlayerType",
        title = stringResource(Res.string.appearance_mini_player_type),
        valueLabel = chosen.label,
        choices = types,
        selectedChoiceId = chosen.id,
    ) { settings.miniPlayerType = MiniPlayerType.valueOf(it) }
    if (!panel) return
    switch(
        id = "showMiniPlayerPlaylistButton",
        title = stringResource(Res.string.add_to_playlist),
        checked = settings.showMiniPlayerPlaylistButton,
    ) { settings.showMiniPlayerPlaylistButton = it }
    switch(
        id = "showMiniPlayerLikeButton",
        title = stringResource(Res.string.action_like),
        checked = settings.showMiniPlayerLikeButton,
    ) { settings.showMiniPlayerLikeButton = it }
    switch(
        id = "showMiniPlayerSubscribeButton",
        title = stringResource(Res.string.subscribe),
        checked = settings.showMiniPlayerSubscribeButton,
    ) { settings.showMiniPlayerSubscribeButton = it }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MiniPlayerButtonList(
    order: List<MiniPlayerButton>,
    shown: (MiniPlayerButton) -> Boolean,
    onOrder: (List<MiniPlayerButton>) -> Unit,
    onShow: (MiniPlayerButton, Boolean) -> Unit,
) {
    fun move(
        from: Int,
        to: Int,
    ) = onOrder(order.toMutableList().apply { add(to, removeAt(from)) })

    Column(Modifier.fillMaxWidth()) {
        order.forEachIndexed { index, button ->
            val label = stringResource(button.label)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(button.icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(label, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyLarge)
                IconButton(onClick = { move(index, index - 1) }, enabled = index > 0, shapes = IconButtonDefaults.shapes()) {
                    Icon(MegaPlayerIcons.Outlined.KeyboardArrowUp, "$label: ${stringResource(Res.string.move_up)}")
                }
                IconButton(onClick = { move(index, index + 1) }, enabled = index < order.lastIndex, shapes = IconButtonDefaults.shapes()) {
                    Icon(MegaPlayerIcons.Outlined.KeyboardArrowDown, "$label: ${stringResource(Res.string.move_down)}")
                }
                ExpressiveSwitch(
                    checked = shown(button),
                    modifier = Modifier.semantics { contentDescription = label },
                    onCheckedChange = { onShow(button, it) },
                )
            }
            if (index < order.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
}
