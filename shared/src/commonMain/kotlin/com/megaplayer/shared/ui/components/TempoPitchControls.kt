@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.delete
import com.megaplayer.shared.generated.resources.done
import com.megaplayer.shared.generated.resources.playback_pitch
import com.megaplayer.shared.generated.resources.playback_speed
import com.megaplayer.shared.generated.resources.playback_speed_value
import com.megaplayer.shared.generated.resources.reset
import com.megaplayer.shared.generated.resources.save
import com.megaplayer.shared.generated.resources.tempo_pitch_decrease
import com.megaplayer.shared.generated.resources.tempo_pitch_delete_preset
import com.megaplayer.shared.generated.resources.tempo_pitch_increase
import com.megaplayer.shared.generated.resources.tempo_pitch_input_range
import com.megaplayer.shared.generated.resources.tempo_pitch_preset_name
import com.megaplayer.shared.generated.resources.tempo_pitch_presets
import com.megaplayer.shared.generated.resources.tempo_pitch_save_preset
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.SliderDetents
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.utils.formatPlaybackPitch
import com.megaplayer.shared.utils.formatPlaybackSpeed
import com.megaplayer.shared.utils.parseTempoPitchInput
import com.megaplayer.shared.utils.playbackPitchToSemitones
import com.megaplayer.shared.utils.semitonesToPlaybackPitch
import com.megaplayer.shared.utils.stepTempoPitchValue
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun TempoPitchControls(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: ((Float) -> Unit)?,
    speedEnabled: Boolean = true,
    varispeed: Boolean = false,
    onDone: () -> Unit,
) {
    val speedLabel = stringResource(Res.string.playback_speed)
    val pitchLabel = stringResource(Res.string.playback_pitch)
    val semitones = playbackPitchToSemitones(pitch)
    val linkPitchToSpeed = varispeed && speedEnabled && onPitchChange != null
    val applySpeed: (Float) -> Unit = { value ->
        onSpeedChange(value)
        if (linkPitchToSpeed) onPitchChange(value)
    }
    val currentSpeed by rememberUpdatedState(speed)
    LaunchedEffect(linkPitchToSpeed) {
        if (linkPitchToSpeed) onPitchChange(currentSpeed)
    }
    val presets = Settings.shared.tempoPitchPresets
    var savingPreset by rememberSaveable { mutableStateOf(false) }
    val presetName = rememberTextFieldState()
    var deletingPresetId by rememberSaveable { mutableStateOf<String?>(null) }
    PopupVisibility(visible = savingPreset) {
        AlertDialog(
            onDismissRequest = { savingPreset = false },
            title = { Text(stringResource(Res.string.tempo_pitch_save_preset)) },
            text = {
                OutlinedTextField(
                    state = presetName,
                    label = { Text(stringResource(Res.string.tempo_pitch_preset_name)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = presetName.text.isNotBlank(),
                    onClick = {
                        Settings.shared.saveTempoPitchPreset(presetName.text.toString(), speed, pitch)
                        savingPreset = false
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { savingPreset = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    presets.firstOrNull { it.id == deletingPresetId }?.let { preset ->
        AlertDialog(
            onDismissRequest = { deletingPresetId = null },
            icon = { Icon(MegaPlayerIcons.Outlined.Delete, contentDescription = null) },
            text = { Text(stringResource(Res.string.tempo_pitch_delete_preset, preset.name)) },
            destructive = true,
            confirmButton = {
                TextButton(onClick = {
                    Settings.shared.deleteTempoPitchPreset(preset.id)
                    deletingPresetId = null
                }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.delete)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { deletingPresetId = null },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TempoPitchSlider(
            label = speedLabel,
            icon = MegaPlayerIcons.Outlined.Speed,
            value = speed,
            defaultValue = 1f,
            valueText = stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(speed)),
            range = 0.5f..2f,
            steps = 29,
            enabled = speedEnabled,
            onValueChange = applySpeed,
        )
        if (!varispeed && onPitchChange != null) {
            TempoPitchSlider(
                label = pitchLabel,
                icon = MegaPlayerIcons.Outlined.MusicNote,
                value = semitones,
                defaultValue = 0f,
                valueText = formatPlaybackPitch(semitones),
                range = -12f..12f,
                steps = 479,
                onValueChange = { onPitchChange(semitonesToPlaybackPitch(it)) },
            )
        }
        if (presets.isNotEmpty()) {
            SheetLabel(stringResource(Res.string.tempo_pitch_presets))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    InputChip(
                        selected = false,
                        onClick = { preset.apply(speedEnabled, varispeed, onSpeedChange, onPitchChange) },
                        enabled = preset.canApply(speedEnabled, varispeed, onPitchChange != null),
                        label = { Text(preset.name) },
                        trailingIcon = {
                            Icon(
                                MegaPlayerIcons.Default.Close,
                                contentDescription = stringResource(Res.string.delete),
                                modifier = Modifier.size(24.dp).clip(CircleShape).clickable { deletingPresetId = preset.id },
                            )
                        },
                    )
                }
            }
        }
        TileGrid(
            listOf(
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.Save,
                    title = stringResource(Res.string.tempo_pitch_save_preset),
                    opensMenu = true,
                    onClick = {
                        presetName.setTextAndPlaceCursorAtEnd("")
                        savingPreset = true
                    },
                ),
            ),
        )
        SheetButtons(
            confirmText = stringResource(Res.string.done),
            onConfirm = onDone,
            dismissText = stringResource(Res.string.reset),
            onDismiss = {
                if (speedEnabled) applySpeed(1f)
                if (!varispeed) onPitchChange?.invoke(1f)
            },
        )
    }
}

@Composable
private fun TempoPitchSlider(
    label: String,
    icon: ImageVector,
    value: Float,
    defaultValue: Float,
    valueText: String,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit,
) {
    val haptics = rememberMegaPlayerHaptics()
    val detents = remember(range, steps) { SliderDetents(range, steps, value) }
    detents.reset(value)
    var editing by rememberSaveable { mutableStateOf(false) }
    SheetCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Text(label, Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
            if (value != defaultValue) {
                IconButton(onClick = { onValueChange(defaultValue) }, enabled = enabled, shapes = IconButtonDefaults.shapes()) {
                    Icon(MegaPlayerIcons.Outlined.RestartAlt, contentDescription = stringResource(Res.string.reset))
                }
            }
            TextButton(onClick = { editing = true }, enabled = enabled, shapes = ButtonDefaults.shapes()) { Text(valueText) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onValueChange(stepTempoPitchValue(value, -0.05f, range)) },
                enabled = enabled && value > range.start,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(MegaPlayerIcons.Filled.Remove, stringResource(Res.string.tempo_pitch_decrease, label))
            }
            val sliderState = rememberSliderState(value = value.coerceIn(range), trackRange = range, steps = steps)
            sliderState.shouldAutoSnap = false
            sliderState.value = value.coerceIn(range)
            Slider(
                state = sliderState,
                onValueChange = {
                    val snapped = (it * 20).roundToInt() / 20f
                    if (detents.moved(snapped)) haptics.perform(HapticEvent.SEGMENT_TICK)
                    onValueChange(snapped)
                },
                enabled = enabled,
                modifier = Modifier.weight(1f).semantics { contentDescription = label },
                colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            )
            IconButton(
                onClick = { onValueChange(stepTempoPitchValue(value, 0.05f, range)) },
                enabled = enabled && value < range.endInclusive,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(MegaPlayerIcons.Filled.Add, stringResource(Res.string.tempo_pitch_increase, label))
            }
        }
    }
    if (editing && enabled) {
        val initialText = remember { formatPlaybackSpeed(value) }
        val input = rememberTextFieldState(initialText, TextRange(0, initialText.length))
        val parsed = parseTempoPitchInput(input.text.toString(), range)
        val focusRequester = remember { FocusRequester() }
        val confirm = {
            if (parsed != null) {
                onValueChange(parsed)
                editing = false
            }
        }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(label) },
            text = {
                OutlinedTextField(
                    state = input,
                    label = { Text(label) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    isError = parsed == null,
                    supportingText = {
                        if (parsed == null) {
                            Text(
                                stringResource(
                                    Res.string.tempo_pitch_input_range,
                                    formatPlaybackSpeed(range.start),
                                    formatPlaybackSpeed(range.endInclusive),
                                ),
                            )
                        }
                    },
                    keyboardOptions =
                        KeyboardOptions(
                            // Some decimal keyboards omit the minus key needed for pitch.
                            keyboardType = if (range.start < 0) KeyboardType.Text else KeyboardType.Decimal,
                            imeAction = ImeAction.Done,
                        ),
                    onKeyboardAction = { confirm() },
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
                LaunchedEffect(Unit) { focusRequester.requestFocus() }
            },
            confirmButton = {
                TextButton(
                    onClick = confirm,
                    enabled = parsed != null,
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.done)) }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}
