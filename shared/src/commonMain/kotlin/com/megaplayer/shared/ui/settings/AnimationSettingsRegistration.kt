package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.appearance_enable_haptic_feedback
import com.megaplayer.shared.generated.resources.appearance_enable_haptic_feedback_description
import com.megaplayer.shared.generated.resources.appearance_player
import com.megaplayer.shared.generated.resources.mini_player_shape_motion
import com.megaplayer.shared.generated.resources.motion_artwork
import com.megaplayer.shared.generated.resources.motion_colors
import com.megaplayer.shared.generated.resources.motion_confetti
import com.megaplayer.shared.generated.resources.motion_fade
import com.megaplayer.shared.generated.resources.motion_from_card
import com.megaplayer.shared.generated.resources.motion_from_card_description
import com.megaplayer.shared.generated.resources.motion_fullscreen
import com.megaplayer.shared.generated.resources.motion_group_general
import com.megaplayer.shared.generated.resources.motion_group_lists
import com.megaplayer.shared.generated.resources.motion_group_pages
import com.megaplayer.shared.generated.resources.motion_group_press
import com.megaplayer.shared.generated.resources.motion_group_switching
import com.megaplayer.shared.generated.resources.motion_haptics_gestures
import com.megaplayer.shared.generated.resources.motion_haptics_taps
import com.megaplayer.shared.generated.resources.motion_list
import com.megaplayer.shared.generated.resources.motion_list_cascade
import com.megaplayer.shared.generated.resources.motion_list_fade
import com.megaplayer.shared.generated.resources.motion_list_none
import com.megaplayer.shared.generated.resources.motion_list_rise
import com.megaplayer.shared.generated.resources.motion_list_stagger
import com.megaplayer.shared.generated.resources.motion_marquee
import com.megaplayer.shared.generated.resources.motion_milliseconds
import com.megaplayer.shared.generated.resources.motion_none
import com.megaplayer.shared.generated.resources.motion_overview
import com.megaplayer.shared.generated.resources.motion_overview_reduced
import com.megaplayer.shared.generated.resources.motion_page
import com.megaplayer.shared.generated.resources.motion_player_buttons
import com.megaplayer.shared.generated.resources.motion_player_expand
import com.megaplayer.shared.generated.resources.motion_player_morph
import com.megaplayer.shared.generated.resources.motion_popup
import com.megaplayer.shared.generated.resources.motion_predictive_back
import com.megaplayer.shared.generated.resources.motion_predictive_back_description
import com.megaplayer.shared.generated.resources.motion_preset
import com.megaplayer.shared.generated.resources.motion_preset_calm
import com.megaplayer.shared.generated.resources.motion_preset_current
import com.megaplayer.shared.generated.resources.motion_preset_lively
import com.megaplayer.shared.generated.resources.motion_press
import com.megaplayer.shared.generated.resources.motion_press_bounce
import com.megaplayer.shared.generated.resources.motion_press_depth
import com.megaplayer.shared.generated.resources.motion_press_none
import com.megaplayer.shared.generated.resources.motion_press_ripple
import com.megaplayer.shared.generated.resources.motion_press_scale
import com.megaplayer.shared.generated.resources.motion_reduce
import com.megaplayer.shared.generated.resources.motion_reduce_always
import com.megaplayer.shared.generated.resources.motion_reduce_never
import com.megaplayer.shared.generated.resources.motion_reduce_system
import com.megaplayer.shared.generated.resources.motion_rise
import com.megaplayer.shared.generated.resources.motion_scale_fade
import com.megaplayer.shared.generated.resources.motion_sections
import com.megaplayer.shared.generated.resources.motion_slide
import com.megaplayer.shared.generated.resources.motion_speed
import com.megaplayer.shared.generated.resources.motion_speed_value
import com.megaplayer.shared.generated.resources.motion_strength
import com.megaplayer.shared.generated.resources.motion_strength_calm
import com.megaplayer.shared.generated.resources.motion_strength_expressive
import com.megaplayer.shared.generated.resources.motion_strength_extra
import com.megaplayer.shared.generated.resources.motion_strength_standard
import com.megaplayer.shared.generated.resources.motion_tabs
import com.megaplayer.shared.generated.resources.motion_title
import com.megaplayer.shared.generated.resources.video
import com.megaplayer.shared.settings.AnimationStrength
import com.megaplayer.shared.settings.ListAppearance
import com.megaplayer.shared.settings.PageTransitionStyle
import com.megaplayer.shared.settings.PlayerExpandAnimation
import com.megaplayer.shared.settings.PopupAnimation
import com.megaplayer.shared.settings.PressEffect
import com.megaplayer.shared.settings.ReduceMotionMode
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SwitchTransition
import com.megaplayer.shared.ui.components.ExpressiveFilterChip
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.enums.enumEntries
import kotlin.math.roundToInt

private class MotionPreset(
    val title: StringResource,
    val strength: AnimationStrength,
    val speed: Float,
    val page: PageTransitionStyle,
    val tabs: SwitchTransition,
    val sections: SwitchTransition,
    val press: PressEffect,
    val pressPercent: Int?,
    val list: ListAppearance,
) {
    fun matches(settings: Settings): Boolean =
        settings.animationStrength == strength && settings.animationSpeed == speed && settings.pageTransition == page &&
            settings.tabTransition == tabs && settings.sectionTransition == sections && settings.pressEffect == press &&
            (pressPercent == null || settings.pressScalePercent == pressPercent) && settings.listAppearance == list

    fun apply(settings: Settings) {
        settings.animationStrength = strength
        settings.animationSpeed = speed
        settings.pageTransition = page
        settings.tabTransition = tabs
        settings.sectionTransition = sections
        settings.pressEffect = press
        pressPercent?.let { settings.pressScalePercent = it }
        settings.listAppearance = list
    }
}

private val motionPresets =
    listOf(
        MotionPreset(
            title = Res.string.motion_preset_calm,
            strength = AnimationStrength.CALM,
            speed = 1f,
            page = PageTransitionStyle.FADE,
            tabs = SwitchTransition.FADE,
            sections = SwitchTransition.FADE,
            press = PressEffect.RIPPLE,
            pressPercent = null,
            list = ListAppearance.NONE,
        ),
        // The way the app moved before these settings.
        MotionPreset(
            title = Res.string.motion_preset_current,
            strength = AnimationStrength.EXPRESSIVE,
            speed = 1f,
            page = PageTransitionStyle.SCALE_FADE,
            tabs = SwitchTransition.SCALE_FADE,
            sections = SwitchTransition.NONE,
            press = PressEffect.RIPPLE,
            pressPercent = 98,
            list = ListAppearance.NONE,
        ),
        MotionPreset(
            title = Res.string.motion_preset_lively,
            strength = AnimationStrength.EXTRA,
            speed = 1.1f,
            page = PageTransitionStyle.SCALE_FADE,
            tabs = SwitchTransition.SLIDE,
            sections = SwitchTransition.SLIDE,
            press = PressEffect.BOUNCE,
            pressPercent = 95,
            list = ListAppearance.CASCADE,
        ),
    )

private val AnimationStrength.title: StringResource
    get() =
        when (this) {
            AnimationStrength.CALM -> Res.string.motion_strength_calm
            AnimationStrength.STANDARD -> Res.string.motion_strength_standard
            AnimationStrength.EXPRESSIVE -> Res.string.motion_strength_expressive
            AnimationStrength.EXTRA -> Res.string.motion_strength_extra
        }

private val ReduceMotionMode.title: StringResource
    get() =
        when (this) {
            ReduceMotionMode.SYSTEM -> Res.string.motion_reduce_system
            ReduceMotionMode.ALWAYS -> Res.string.motion_reduce_always
            ReduceMotionMode.NEVER -> Res.string.motion_reduce_never
        }

private val PageTransitionStyle.title: StringResource
    get() =
        when (this) {
            PageTransitionStyle.NONE -> Res.string.motion_none
            PageTransitionStyle.FADE -> Res.string.motion_fade
            PageTransitionStyle.SLIDE -> Res.string.motion_slide
            PageTransitionStyle.SCALE_FADE -> Res.string.motion_scale_fade
            PageTransitionStyle.RISE -> Res.string.motion_rise
        }

private val PopupAnimation.title: StringResource
    get() =
        when (this) {
            PopupAnimation.NONE -> Res.string.motion_none
            PopupAnimation.FADE -> Res.string.motion_fade
            PopupAnimation.SCALE_FADE -> Res.string.motion_scale_fade
        }

private val SwitchTransition.title: StringResource
    get() =
        when (this) {
            SwitchTransition.NONE -> Res.string.motion_none
            SwitchTransition.FADE -> Res.string.motion_fade
            SwitchTransition.SLIDE -> Res.string.motion_slide
            SwitchTransition.SCALE_FADE -> Res.string.motion_scale_fade
        }

private val PressEffect.title: StringResource
    get() =
        when (this) {
            PressEffect.NONE -> Res.string.motion_press_none
            PressEffect.RIPPLE -> Res.string.motion_press_ripple
            PressEffect.SCALE -> Res.string.motion_press_scale
            PressEffect.BOUNCE -> Res.string.motion_press_bounce
        }

private val ListAppearance.title: StringResource
    get() =
        when (this) {
            ListAppearance.NONE -> Res.string.motion_list_none
            ListAppearance.FADE -> Res.string.motion_list_fade
            ListAppearance.RISE -> Res.string.motion_list_rise
            ListAppearance.CASCADE -> Res.string.motion_list_cascade
        }

private val PlayerExpandAnimation.title: StringResource
    get() =
        when (this) {
            PlayerExpandAnimation.MORPH -> Res.string.motion_player_morph
            PlayerExpandAnimation.SLIDE -> Res.string.motion_slide
            PlayerExpandAnimation.FADE -> Res.string.motion_fade
        }

/** A choice between the values of an enum, stored under the names of the enum. */
@Composable
private inline fun <reified E : Enum<E>> SettingsGroupRegistryBuilder.enumChoice(
    id: String,
    title: StringResource,
    selected: E,
    label: (E) -> StringResource,
    crossinline onSelected: (E) -> Unit,
) = choice(
    id = id,
    title = stringResource(title),
    valueLabel = stringResource(label(selected)),
    choices = enumEntries<E>().map { SettingsChoice(it.name, stringResource(label(it))) },
    selectedChoiceId = selected.name,
) { onSelected(enumValueOf<E>(it)) }

@Composable
private fun motionSpeedLabel(speed: Float): String =
    stringResource(Res.string.motion_speed_value, ((speed * 10).roundToInt() / 10f).toString())

@Composable
private fun PresetChips(onChanged: () -> Unit) {
    val settings = Settings.shared
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(stringResource(Res.string.motion_preset), style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            motionPresets.forEach { preset ->
                ExpressiveFilterChip(
                    selected = preset.matches(settings),
                    onClick = {
                        preset.apply(settings)
                        onChanged()
                    },
                    label = { Text(stringResource(preset.title)) },
                )
            }
        }
    }
}

@Composable
internal fun SettingsUiRegistryBuilder.registerAnimationSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    page(
        id = SettingsPageId.ANIMATIONS,
        title = stringResource(Res.string.motion_title),
        subtitle =
            if (settings.reduceMotionMode == ReduceMotionMode.ALWAYS) {
                stringResource(Res.string.motion_overview_reduced)
            } else {
                stringResource(
                    Res.string.motion_overview,
                    stringResource(settings.animationStrength.title),
                    motionSpeedLabel(settings.animationSpeed),
                )
            },
        icon = MegaPlayerIcons.Outlined.Star,
        tone = SettingsTone.CYAN,
        preview = { AnimationsPreview(it) },
    ) {
        group("motionGeneral", stringResource(Res.string.motion_group_general)) {
            custom(id = "motionPreset", title = stringResource(Res.string.motion_preset)) { PresetChips(it) }
            enumChoice("animationStrength", Res.string.motion_strength, settings.animationStrength, { it.title }) {
                settings.animationStrength = it
            }
            slider(
                id = "animationSpeed",
                title = stringResource(Res.string.motion_speed),
                valueLabel = motionSpeedLabel(settings.animationSpeed),
                value = settings.animationSpeed,
                range = 0.5f..2f,
                steps = 14,
                valueFormatter = { motionSpeedLabel(it) },
            ) { settings.animationSpeed = (it * 10).roundToInt() / 10f }
            enumChoice("reduceMotionMode", Res.string.motion_reduce, settings.reduceMotionMode, { it.title }) {
                settings.reduceMotionMode = it
            }
        }
        group("motionPages", stringResource(Res.string.motion_group_pages)) {
            enumChoice("pageTransition", Res.string.motion_page, settings.pageTransition, { it.title }) { settings.pageTransition = it }
            switch(
                id = "pageOpenFromCard",
                title = stringResource(Res.string.motion_from_card),
                description = stringResource(Res.string.motion_from_card_description),
                checked = settings.pageOpenFromCard,
            ) { settings.pageOpenFromCard = it }
            switch(
                id = "predictiveBackAnimation",
                title = stringResource(Res.string.motion_predictive_back),
                description = stringResource(Res.string.motion_predictive_back_description),
                checked = settings.predictiveBackAnimation,
            ) { settings.predictiveBackAnimation = it }
            enumChoice("popupAnimation", Res.string.motion_popup, settings.popupAnimation, { it.title }) { settings.popupAnimation = it }
        }
        group("motionSwitching", stringResource(Res.string.motion_group_switching)) {
            enumChoice("tabTransition", Res.string.motion_tabs, settings.tabTransition, { it.title }) { settings.tabTransition = it }
            enumChoice("sectionTransition", Res.string.motion_sections, settings.sectionTransition, { it.title }) {
                settings.sectionTransition = it
            }
        }
        group("motionPress", stringResource(Res.string.motion_group_press)) {
            enumChoice("pressEffect", Res.string.motion_press, settings.pressEffect, { it.title }) { settings.pressEffect = it }
            if (settings.pressEffect == PressEffect.SCALE || settings.pressEffect == PressEffect.BOUNCE) {
                slider(
                    id = "pressScalePercent",
                    title = stringResource(Res.string.motion_press_depth),
                    valueLabel = "${settings.pressScalePercent}%",
                    value = settings.pressScalePercent.toFloat(),
                    range = 90f..100f,
                    steps = 9,
                    valueFormatter = { "${it.roundToInt()}%" },
                ) { settings.pressScalePercent = it.roundToInt() }
            }
            switch(
                id = "playerButtonMorph",
                title = stringResource(Res.string.motion_player_buttons),
                checked = settings.playerButtonMorph,
            ) { settings.playerButtonMorph = it }
            switch(
                id = "enableHapticFeedback",
                title = stringResource(Res.string.appearance_enable_haptic_feedback),
                description = stringResource(Res.string.appearance_enable_haptic_feedback_description),
                checked = settings.enableHapticFeedback,
            ) { settings.enableHapticFeedback = it }
            switch(
                id = "hapticsTaps",
                title = stringResource(Res.string.motion_haptics_taps),
                checked = settings.hapticsTaps,
                enabled = settings.enableHapticFeedback,
            ) { settings.hapticsTaps = it }
            switch(
                id = "hapticsGestures",
                title = stringResource(Res.string.motion_haptics_gestures),
                checked = settings.hapticsGestures,
                enabled = settings.enableHapticFeedback,
            ) { settings.hapticsGestures = it }
        }
        group("motionLists", stringResource(Res.string.motion_group_lists)) {
            enumChoice("listAppearance", Res.string.motion_list, settings.listAppearance, { it.title }) { settings.listAppearance = it }
            if (settings.listAppearance == ListAppearance.CASCADE) {
                slider(
                    id = "listStaggerMs",
                    title = stringResource(Res.string.motion_list_stagger),
                    valueLabel = stringResource(Res.string.motion_milliseconds, settings.listStaggerMs),
                    value = settings.listStaggerMs.toFloat(),
                    range = 0f..80f,
                    steps = 7,
                    valueFormatter = { stringResource(Res.string.motion_milliseconds, it.roundToInt()) },
                ) { settings.listStaggerMs = (it / 10).roundToInt() * 10 }
            }
        }
        group("motionPlayer", stringResource(Res.string.appearance_player)) {
            enumChoice("playerExpandAnimation", Res.string.motion_player_expand, settings.playerExpandAnimation, { it.title }) {
                settings.playerExpandAnimation = it
            }
            switch(
                id = "artworkTransition",
                title = stringResource(Res.string.motion_artwork),
                checked = settings.artworkTransition,
            ) { settings.artworkTransition = it }
            switch(
                id = "colorTransition",
                title = stringResource(Res.string.motion_colors),
                checked = settings.colorTransition,
            ) { settings.colorTransition = it }
            switch(
                id = "titleMarquee",
                title = stringResource(Res.string.motion_marquee),
                checked = settings.titleMarquee,
            ) { settings.titleMarquee = it }
            switch(
                id = "expressiveMiniPlayerShapeMotion",
                title = stringResource(Res.string.mini_player_shape_motion),
                checked = settings.expressiveMiniPlayerShapeMotion,
            ) { settings.expressiveMiniPlayerShapeMotion = it }
        }
        group("motionVideo", stringResource(Res.string.video)) {
            slider(
                id = "videoFullscreenDurationMs",
                title = stringResource(Res.string.motion_fullscreen),
                valueLabel = stringResource(Res.string.motion_milliseconds, settings.videoFullscreenDurationMs),
                value = settings.videoFullscreenDurationMs.toFloat(),
                range = 0f..600f,
                steps = 11,
                valueFormatter = { stringResource(Res.string.motion_milliseconds, it.roundToInt()) },
            ) { settings.videoFullscreenDurationMs = (it / 50).roundToInt() * 50 }
            switch(
                id = "subscribeConfetti",
                title = stringResource(Res.string.motion_confetti),
                checked = settings.subscribeConfetti,
            ) { settings.subscribeConfetti = it }
        }
    }
}
