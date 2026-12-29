@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.settings.CaptionEdge
import com.megaplayer.shared.settings.CaptionFont
import com.megaplayer.shared.settings.CaptionPosition
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val textColors =
    listOf(
        0xFFFFFFFFL to Res.string.settings_color_white,
        0xFFFFE14DL to Res.string.settings_color_yellow,
        0xFF7EE8FAL to Res.string.settings_color_light_blue,
        0xFF9DF59DL to Res.string.settings_color_green,
        0xFFFFB3C7L to Res.string.settings_color_pink,
    )
private val backgroundColors =
    listOf(
        0xFF000000L to Res.string.settings_color_black,
        0xFF1B2A4AL to Res.string.settings_color_dark_blue,
        0xFF4A1B1BL to Res.string.settings_color_dark_red,
        0xFFFFFFFFL to Res.string.settings_color_white,
    )

/** The languages asked for most, named in themselves; the rest come from the list of content languages. */
private val commonLanguages =
    listOf(
        SettingsChoice("ru", "Русский"),
        SettingsChoice("uk", "Українська"),
        SettingsChoice("en", "English"),
        SettingsChoice("ja", "日本語"),
    )

@Composable
internal fun SettingsUiRegistryBuilder.registerCaptionSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val known = commonLanguages.map { it.id }
    val otherLanguages =
        host.hostChoices[SettingsHostChoice.CONTENT_LANGUAGE].orEmpty().filter { it.id !in known && it.id.first().isLowerCase() }
    val languages = commonLanguages + otherLanguages
    page(
        id = SettingsPageId.CAPTIONS,
        title = stringResource(Res.string.subtitles),
        subtitle = stringResource(Res.string.settings_captions_subtitle),
        icon = MegaPlayerIcons.Filled.ClosedCaption,
        tone = SettingsTone.CYAN,
        preview = { CaptionSettingsPreview(it) },
    ) {
        group("captionsStart", stringResource(Res.string.settings_captions_group_start)) {
            switch(
                id = "captionsDefaultOn",
                title = stringResource(Res.string.settings_captions_default_on),
                checked = settings.captionsDefaultOn,
            ) { settings.captionsDefaultOn = it }
            valueChoice(
                id = "captionsPreferredLanguage",
                title = stringResource(Res.string.settings_captions_language),
                choices = listOf(SettingsChoice("LAST", stringResource(Res.string.settings_captions_language_last))) + languages,
                selected = settings.captionsPreferredLanguage,
            ) { settings.captionsPreferredLanguage = it }
            valueChoice(
                id = "captionsFallbackLanguage",
                title = stringResource(Res.string.settings_captions_fallback),
                choices =
                    listOf(
                        SettingsChoice("NONE", stringResource(Res.string.settings_captions_fallback_none)),
                        SettingsChoice("ANY", stringResource(Res.string.settings_captions_fallback_any)),
                    ) + languages,
                selected = settings.captionsFallbackLanguage,
            ) { settings.captionsFallbackLanguage = it }
            switch(
                id = "captionsAllowAutomatic",
                title = stringResource(Res.string.settings_captions_automatic),
                description = stringResource(Res.string.settings_captions_automatic_desc),
                checked = settings.captionsAllowAutomatic,
            ) { settings.captionsAllowAutomatic = it }
        }
        group("captionsLook", stringResource(Res.string.settings_captions_group_look)) {
            val own = !settings.captionsUseSystemStyle
            switch(
                id = "captionsUseSystemStyle",
                title = stringResource(Res.string.settings_captions_system),
                description = stringResource(Res.string.settings_captions_system_desc),
                checked = settings.captionsUseSystemStyle,
            ) { settings.captionsUseSystemStyle = it }
            inlineSlider(
                id = "captionsTextScale",
                title = stringResource(Res.string.settings_captions_size),
                valueLabel = percent((settings.captionsTextScale * 100).roundToInt()),
                value = settings.captionsTextScale * 100,
                defaultValue = settings.defaultValue(settings::captionsTextScale) * 100,
                range = 50f..200f,
                steps = 14,
                enabled = own,
            ) { settings.captionsTextScale = (it / 10).roundToInt() / 10f }
            colorChoice(
                id = "captionsTextColor",
                title = stringResource(Res.string.settings_captions_text_color),
                colors = textColors,
                selected = settings.captionsTextColor,
                enabled = own,
            ) { settings.captionsTextColor = it }
            colorChoice(
                id = "captionsBackgroundColor",
                title = stringResource(Res.string.settings_captions_background_color),
                colors = backgroundColors,
                selected = settings.captionsBackgroundColor,
                enabled = own,
            ) { settings.captionsBackgroundColor = it }
            inlineSlider(
                id = "captionsBackgroundOpacity",
                title = stringResource(Res.string.settings_captions_background_opacity),
                valueLabel = percent(settings.captionsBackgroundOpacity),
                value = settings.captionsBackgroundOpacity.toFloat(),
                defaultValue = settings.defaultValue(settings::captionsBackgroundOpacity).toFloat(),
                range = 0f..100f,
                steps = 19,
                enabled = own,
            ) { settings.captionsBackgroundOpacity = (it / 5).roundToInt() * 5 }
            valueChoice(
                id = "captionsFont",
                title = stringResource(Res.string.settings_captions_font),
                choices = CaptionFont.entries.map { SettingsChoice(it.name, stringResource(it.label)) },
                selected = settings.captionsFont.name,
                enabled = own,
            ) { settings.captionsFont = CaptionFont.valueOf(it) }
            switch(
                id = "captionsBold",
                title = stringResource(Res.string.settings_captions_bold),
                checked = settings.captionsBold,
                enabled = own,
            ) { settings.captionsBold = it }
            valueChoice(
                id = "captionsEdge",
                title = stringResource(Res.string.settings_captions_edge),
                choices = CaptionEdge.entries.map { SettingsChoice(it.name, stringResource(it.label)) },
                selected = settings.captionsEdge.name,
                enabled = own,
            ) { settings.captionsEdge = CaptionEdge.valueOf(it) }
        }
        group("captionsPlace", stringResource(Res.string.settings_captions_position)) {
            valueChoice(
                id = "captionsPosition",
                title = stringResource(Res.string.settings_captions_position),
                choices =
                    listOf(
                        SettingsChoice(CaptionPosition.BOTTOM.name, stringResource(Res.string.settings_captions_position_bottom)),
                        SettingsChoice(CaptionPosition.TOP.name, stringResource(Res.string.settings_captions_position_top)),
                    ),
                selected = settings.captionsPosition.name,
            ) { settings.captionsPosition = CaptionPosition.valueOf(it) }
            inlineSlider(
                id = "captionsOffsetDp",
                title = stringResource(Res.string.settings_captions_offset),
                valueLabel = "${settings.captionsOffsetDp} dp",
                value = settings.captionsOffsetDp.toFloat(),
                defaultValue = settings.defaultValue(settings::captionsOffsetDp).toFloat(),
                range = 0f..120f,
                steps = 29,
            ) { settings.captionsOffsetDp = (it / 4).roundToInt() * 4 }
            inlineSlider(
                id = "captionsDelayMs",
                title = stringResource(Res.string.settings_captions_delay),
                description = stringResource(Res.string.settings_captions_delay_desc),
                valueLabel = stringResource(Res.string.settings_seconds_short, tenths(settings.captionsDelayMs, signed = true)),
                value = settings.captionsDelayMs.toFloat(),
                defaultValue = settings.defaultValue(settings::captionsDelayMs).toFloat(),
                range = -5_000f..5_000f,
                steps = 99,
            ) { settings.captionsDelayMs = (it / 100).roundToInt() * 100 }
        }
    }
}

private val CaptionFont.label: StringResource
    get() =
        when (this) {
            CaptionFont.APP -> Res.string.settings_captions_font_app
            CaptionFont.SANS -> Res.string.settings_captions_font_sans
            CaptionFont.SERIF -> Res.string.settings_captions_font_serif
            CaptionFont.MONO -> Res.string.settings_captions_font_mono
            CaptionFont.CASUAL -> Res.string.settings_captions_font_casual
        }

private val CaptionEdge.label: StringResource
    get() =
        when (this) {
            CaptionEdge.NONE -> Res.string.settings_captions_edge_none
            CaptionEdge.SHADOW -> Res.string.settings_captions_edge_shadow
            CaptionEdge.OUTLINE -> Res.string.settings_captions_edge_outline
        }

private fun percent(value: Int) = "$value %"

/** Milliseconds as seconds with one digit after the point. */
internal fun tenths(
    ms: Int,
    signed: Boolean = false,
): String {
    val sign =
        when {
            ms < 0 -> "−"
            signed && ms > 0 -> "+"
            else -> ""
        }
    val absolute = if (ms < 0) -ms else ms
    val digit = absolute % 1000 / 100
    return "$sign${absolute / 1000}${if (digit == 0) "" else ".$digit"}"
}

/** A choice whose row names the selected value. */
internal fun SettingsGroupRegistryBuilder.valueChoice(
    id: String,
    title: String,
    choices: List<SettingsChoice>,
    selected: String,
    description: String? = null,
    enabled: Boolean = true,
    onSelected: (String) -> Unit,
) = choice(
    id = id,
    title = title,
    description = description,
    valueLabel = choices.firstOrNull { it.id == selected }?.label ?: selected,
    choices = choices,
    selectedChoiceId = selected,
    enabled = enabled,
    onChoiceSelected = onSelected,
)

private fun SettingsGroupRegistryBuilder.colorChoice(
    id: String,
    title: String,
    colors: List<Pair<Long, StringResource>>,
    selected: Long,
    enabled: Boolean,
    onSelected: (Long) -> Unit,
) = custom(id, title, enabled = enabled) { onSettingValueChanged ->
    Column(Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.38f).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        FlowRow(Modifier.padding(top = 4.dp).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colors.forEach { (value, name) ->
                val color = Color(value.toInt())
                val label = stringResource(name)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .selectable(selected == value, enabled = enabled, role = Role.RadioButton) {
                                onSelected(value)
                                onSettingValueChanged()
                            }.semantics { contentDescription = label }
                            .padding(4.dp)
                            .background(color, CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                ) {
                    if (selected == value) {
                        Icon(
                            MegaPlayerIcons.Filled.Check,
                            contentDescription = null,
                            tint = if (color.luminance() > 0.4f) Color.Black else Color.White,
                        )
                    }
                }
            }
        }
    }
}
