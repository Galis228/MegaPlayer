package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.percent_symbol
import com.megaplayer.shared.generated.resources.video_button_icon
import com.megaplayer.shared.generated.resources.video_button_icon_variant
import com.megaplayer.shared.generated.resources.video_button_more_warning
import com.megaplayer.shared.generated.resources.video_button_off
import com.megaplayer.shared.generated.resources.video_button_opacity
import com.megaplayer.shared.generated.resources.video_button_place
import com.megaplayer.shared.generated.resources.video_button_place_moved
import com.megaplayer.shared.generated.resources.video_button_place_row
import com.megaplayer.shared.generated.resources.video_button_play_warning
import com.megaplayer.shared.generated.resources.video_button_reset
import com.megaplayer.shared.generated.resources.video_button_size
import com.megaplayer.shared.generated.resources.video_button_to_row
import com.megaplayer.shared.generated.resources.video_button_visible
import com.megaplayer.shared.generated.resources.video_buttons_all
import com.megaplayer.shared.generated.resources.video_buttons_expand
import com.megaplayer.shared.generated.resources.video_buttons_pick
import com.megaplayer.shared.generated.resources.video_buttons_pick_hint
import com.megaplayer.shared.generated.resources.video_buttons_reset_all
import com.megaplayer.shared.generated.resources.video_buttons_reset_all_confirm
import com.megaplayer.shared.generated.resources.video_buttons_subtitle
import com.megaplayer.shared.generated.resources.video_buttons_tab_compact
import com.megaplayer.shared.generated.resources.video_buttons_tab_full
import com.megaplayer.shared.generated.resources.video_buttons_title
import com.megaplayer.shared.settings.VideoButton
import com.megaplayer.shared.settings.VideoButtonLook
import com.megaplayer.shared.settings.VideoButtonOpacities
import com.megaplayer.shared.settings.VideoButtonSizes
import com.megaplayer.shared.ui.components.FilledTonalButton
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.video.icon
import com.megaplayer.shared.ui.video.icons
import com.megaplayer.shared.ui.video.label
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val UsualLook = VideoButtonLook()
private const val FULL_PLAYER = "full"
private const val COMPACT_PLAYER = "compact"

/** The buttons over a video, in full screen and in the small player: each has a look and a place of its own. */
@Composable
internal fun SettingsUiRegistryBuilder.registerVideoButtonSettings(
    @Suppress("UNUSED_PARAMETER") host: SharedSettingsHost,
) {
    val tabNames =
        listOf(
            SettingsChoice(FULL_PLAYER, stringResource(Res.string.video_buttons_tab_full)),
            SettingsChoice(COMPACT_PLAYER, stringResource(Res.string.video_buttons_tab_compact)),
        )
    val tabs = remember(tabNames.map { it.label }) { SettingsPageTabs(tabNames) }
    val editor = remember(tabs) { VideoButtonEditor { tabs.selected == COMPACT_PLAYER } }
    page(
        id = SettingsPageId.VIDEO_BUTTONS,
        title = stringResource(Res.string.video_buttons_title),
        subtitle = stringResource(Res.string.video_buttons_subtitle),
        icon = MegaPlayerIcons.Outlined.GridView,
        tone = SettingsTone.ORANGE,
        preview = { modifier -> VideoButtonsScreen(editor, modifier) },
        tabs = tabs,
    ) {
        group("videoButtonsPick", stringResource(Res.string.video_buttons_pick)) {
            custom("videoButtonPick", stringResource(Res.string.video_buttons_pick)) { ButtonPicker(editor) }
        }
        ChosenButton(editor)
        group("videoButtonsAll", stringResource(Res.string.video_buttons_all)) {
            action(
                id = "videoButtonsReset",
                title = stringResource(Res.string.video_buttons_reset_all),
                confirmationMessage = stringResource(Res.string.video_buttons_reset_all_confirm),
                enabled = editor.isChanged,
            ) { editor.resetAll() }
        }
    }
}

@Composable
private fun SettingsPageRegistryBuilder.ChosenButton(editor: VideoButtonEditor) {
    val button = editor.selected
    val look = editor.look
    val percent = stringResource(Res.string.percent_symbol)
    group("videoButtonsChosen", stringResource(button.label(editor.compact))) {
        switch(
            id = "videoButtonVisible",
            title = stringResource(Res.string.video_button_visible),
            description =
                when (button) {
                    VideoButton.PLAY -> stringResource(Res.string.video_button_play_warning)
                    VideoButton.MORE -> stringResource(Res.string.video_button_more_warning)
                    else -> null
                },
            checked = look.visible,
        ) { editor.change(editor.look.copy(visible = it)) }
        inlineSlider(
            id = "videoButtonSize",
            title = stringResource(Res.string.video_button_size),
            valueLabel = "${look.sizePercent}$percent",
            value = look.sizePercent.toFloat(),
            defaultValue = UsualLook.sizePercent.toFloat(),
            range = VideoButtonSizes.first.toFloat()..VideoButtonSizes.last.toFloat(),
            steps = 13,
            enabled = look.visible,
        ) { editor.change(editor.look.copy(sizePercent = it.roundToInt())) }
        inlineSlider(
            id = "videoButtonOpacity",
            title = stringResource(Res.string.video_button_opacity),
            valueLabel = "${look.opacityPercent}$percent",
            value = look.opacityPercent.toFloat(),
            defaultValue = UsualLook.opacityPercent.toFloat(),
            range = VideoButtonOpacities.first.toFloat()..VideoButtonOpacities.last.toFloat(),
            steps = 15,
            enabled = look.visible,
        ) { editor.change(editor.look.copy(opacityPercent = it.roundToInt())) }
        custom("videoButtonIcon", stringResource(Res.string.video_button_icon), enabled = look.visible) {
            IconChoice(button.icons(editor.compact), look.icon, enabled = look.visible) { editor.change(editor.look.copy(icon = it)) }
        }
        custom("videoButtonPlace", stringResource(Res.string.video_button_place), enabled = look.visible) { PlaceControls(editor) }
        action(
            id = "videoButtonReset",
            title = stringResource(Res.string.video_button_reset),
            enabled = look != UsualLook,
        ) { editor.change(UsualLook) }
    }
}

/** All the buttons, also those that are switched off and so are not in the example. */
@Composable
private fun ButtonPicker(editor: VideoButtonEditor) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val off = stringResource(Res.string.video_button_off)
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(Res.string.video_buttons_pick_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            editor.buttons.forEach { button ->
                val look = editor.layout[button]
                IconTile(
                    icon = button.icon(look.icon, editor.compact),
                    name = stringResource(button.label(editor.compact)),
                    chosen = button == editor.selected,
                    enabled = true,
                    modifier = if (look.visible) Modifier else Modifier.semantics { stateDescription = off },
                    iconAlpha = if (look.visible) 1f else 0.35f,
                ) { editor.selected = button }
            }
        }
        FilledTonalButton(onClick = { expanded = true }) { Text(stringResource(Res.string.video_buttons_expand)) }
    }
    if (expanded) VideoButtonsDialog(editor) { expanded = false }
}

@Composable
private fun IconChoice(
    icons: List<ImageVector>,
    chosen: Int,
    enabled: Boolean,
    onChosen: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(Res.string.video_button_icon), style = MaterialTheme.typography.bodyLarge)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // A saved number without an icon shows the first one, as the player does.
            val shown = chosen.takeIf { it in icons.indices } ?: 0
            icons.forEachIndexed { index, icon ->
                IconTile(
                    icon = icon,
                    name = stringResource(Res.string.video_button_icon_variant, index + 1),
                    chosen = index == shown,
                    enabled = enabled,
                ) { onChosen(index) }
            }
        }
    }
}

@Composable
private fun IconTile(
    icon: ImageVector,
    name: String,
    chosen: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    iconAlpha: Float = 1f,
    onClick: () -> Unit,
) {
    val haptics = rememberMegaPlayerHaptics()
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (chosen) 24.dp else 14.dp)
    Box(
        modifier
            .size(48.dp)
            .clip(shape)
            .background(if (chosen) colors.primaryContainer else colors.surfaceContainerHighest)
            .then(if (chosen) Modifier.border(2.dp, colors.primary, shape) else Modifier)
            .selectable(chosen, enabled = enabled, role = Role.RadioButton) {
                haptics.toggle(true)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = name,
            tint = if (chosen) colors.onPrimaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.size(24.dp).graphicsLayer { alpha = iconAlpha },
        )
    }
}

@Composable
private fun PlaceControls(editor: VideoButtonEditor) {
    val look = editor.look
    val moved = look.place != null
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
        Text(stringResource(Res.string.video_button_place), style = MaterialTheme.typography.bodyLarge)
        Text(
            stringResource(if (moved) Res.string.video_button_place_moved else Res.string.video_button_place_row),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(verticalArrangement = Arrangement.Center) {
            Row { NudgeButtons(editor, enabled = look.visible) }
            TextButton(onClick = { editor.change(editor.look.copy(place = null)) }, enabled = look.visible && moved) {
                Text(stringResource(Res.string.video_button_to_row))
            }
        }
    }
}
