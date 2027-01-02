/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.equalizer

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.equalizer.EqualizerPreset
import com.megaplayer.shared.equalizer.EqualizerProfile
import com.megaplayer.shared.equalizer.EqualizerProfiles
import com.megaplayer.shared.equalizer.bandsByFrequency
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.delete
import com.megaplayer.shared.generated.resources.edit_in_metroeq
import com.megaplayer.shared.generated.resources.eq_disabled
import com.megaplayer.shared.generated.resources.eq_wizard
import com.megaplayer.shared.generated.resources.equalizer
import com.megaplayer.shared.generated.resources.equalizer_invalid_profile
import com.megaplayer.shared.generated.resources.equalizer_stream_unavailable
import com.megaplayer.shared.generated.resources.import_from_file
import com.megaplayer.shared.generated.resources.metroeq_delete_profile_confirm
import com.megaplayer.shared.generated.resources.metroeq_discard_changes
import com.megaplayer.shared.generated.resources.metroeq_presets
import com.megaplayer.shared.generated.resources.metroeq_profiles
import com.megaplayer.shared.generated.resources.metroeq_switch_profile_confirm
import com.megaplayer.shared.generated.resources.metroeq_unsaved_changes
import com.megaplayer.shared.generated.resources.save
import com.megaplayer.shared.generated.resources.system_equalizer
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.PlayerMenuAction
import com.megaplayer.shared.ui.components.PopupContent
import com.megaplayer.shared.ui.components.PopupVisibility
import com.megaplayer.shared.ui.components.SheetCard
import com.megaplayer.shared.ui.components.SheetChips
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.components.TileGrid
import com.megaplayer.shared.ui.components.TileSheet
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun EqualizerDialog(
    onDismiss: () -> Unit,
    rememberProfilePicker: (@Composable (onPicked: (fileName: String, content: String) -> Unit) -> () -> Unit)? = null,
    isAudioProcessingAvailable: Boolean = true,
    onOpenSystemEqualizer: (() -> Unit)? = null,
    onBack: (() -> Unit)? = null,
    metroEqContent: (@Composable (onDismiss: () -> Unit, onBack: () -> Unit, searchAutoEq: Boolean) -> Unit)? = null,
) {
    var visible by remember { mutableStateOf(true) }
    var openMetroEq by remember { mutableStateOf(false) }
    var searchAutoEq by remember { mutableStateOf(false) }
    var editorVisible by remember { mutableStateOf(false) }
    PopupVisibility(
        visible = visible,
        onHidden = { if (openMetroEq) editorVisible = true else onDismiss() },
    ) {
        EqualizerProfileDialog(
            onDismiss = { visible = false },
            rememberProfilePicker = rememberProfilePicker,
            isAudioProcessingAvailable = isAudioProcessingAvailable,
            onOpenSystemEqualizer = onOpenSystemEqualizer,
            onOpenMetroEq = { search ->
                searchAutoEq = search
                openMetroEq = true
                visible = false
            },
            onBack = onBack,
        )
    }
    if (editorVisible) {
        if (metroEqContent != null) {
            metroEqContent(
                onDismiss,
                {
                    editorVisible = false
                    openMetroEq = false
                    visible = true
                },
                searchAutoEq,
            )
        } else {
            var editorDialogVisible by remember { mutableStateOf(true) }
            PopupVisibility(visible = editorDialogVisible, onHidden = onDismiss) {
                MetroEqDialog(
                    onDismiss = { editorDialogVisible = false },
                    rememberProfilePicker = rememberProfilePicker,
                    isAudioProcessingAvailable = isAudioProcessingAvailable,
                    initialAutoEqSearch = searchAutoEq,
                )
            }
        }
    }
}

@Composable
private fun EqualizerProfileDialog(
    onDismiss: () -> Unit,
    rememberProfilePicker: (@Composable (onPicked: (fileName: String, content: String) -> Unit) -> () -> Unit)?,
    isAudioProcessingAvailable: Boolean,
    onOpenSystemEqualizer: (() -> Unit)?,
    onOpenMetroEq: (searchAutoEq: Boolean) -> Unit,
    onBack: (() -> Unit)?,
) {
    val profiles = EqualizerProfiles.profiles
    val activeId = EqualizerProfiles.activeProfileId
    val enabled = EqualizerProfiles.isEnabled
    var importError by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var deletingProfile by remember { mutableStateOf<EqualizerProfile?>(null) }
    var pendingProfileChange by remember { mutableStateOf<(() -> Unit)?>(null) }
    val pickFile =
        rememberProfilePicker?.invoke { name, content ->
            importError = runCatching { EqualizerProfiles.importText(name, content) }.isFailure
        }

    fun changeProfile(action: () -> Unit) {
        if (EqualizerProfiles.hasUnsavedChanges) pendingProfileChange = action else action()
    }

    val active = EqualizerProfiles.activeProfile
    val activePreset = EqualizerPreset.entries.firstOrNull { it.profileId == activeId }
    val presets = EqualizerPreset.entries.map { it to presetName(it) }
    val offLabel = stringResource(Res.string.eq_disabled)
    val savedActive = profiles.firstOrNull { it.id == activeId }
    TileSheet(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.equalizer),
        icon = MegaPlayerIcons.Outlined.BarChart,
        supportingText = if (enabled) activePreset?.let { presetName(it) } ?: active?.name else offLabel,
        onBack = onBack,
    ) {
        if (!isAudioProcessingAvailable) EqualizerWarning(stringResource(Res.string.equalizer_stream_unavailable))
        if (importError) EqualizerWarning(stringResource(Res.string.equalizer_invalid_profile))
        BandBars(active.takeIf { enabled })
        SheetChips(
            options = listOf(OFF to offLabel) + presets.map { (preset, name) -> preset.profileId to name },
            selected = if (enabled) activePreset?.profileId else OFF,
            title = stringResource(Res.string.metroeq_presets),
        ) { id ->
            when (id) {
                OFF -> {
                    EqualizerProfiles.setEnabled(false)
                }

                activeId -> {
                    EqualizerProfiles.setEnabled(true)
                }

                else -> {
                    val (preset, name) = presets.first { it.first.profileId == id }
                    changeProfile { EqualizerProfiles.activatePreset(preset, name) }
                }
            }
        }
        if (profiles.isNotEmpty()) {
            SheetChips(
                options = profiles.map { it.id to it.name },
                selected = savedActive?.id.takeIf { enabled },
                title = stringResource(Res.string.metroeq_profiles),
            ) { id ->
                if (id == activeId) EqualizerProfiles.setEnabled(true) else changeProfile { EqualizerProfiles.setActive(id) }
            }
        }
        TileGrid(
            listOfNotNull(
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.Tune,
                    title = stringResource(Res.string.edit_in_metroeq),
                    opensMenu = true,
                    onClick = { onOpenMetroEq(false) },
                ),
                PlayerMenuAction(
                    icon = MegaPlayerIcons.Outlined.Search,
                    title = stringResource(Res.string.eq_wizard),
                    opensMenu = true,
                    onClick = { changeProfile { onOpenMetroEq(true) } },
                ),
                pickFile?.let { pick ->
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.UploadFile,
                        title = stringResource(Res.string.import_from_file),
                        onClick = { changeProfile(pick) },
                    )
                },
                onOpenSystemEqualizer?.let {
                    PlayerMenuAction(MegaPlayerIcons.Outlined.Settings, stringResource(Res.string.system_equalizer), onClick = it)
                },
                savedActive?.let { profile ->
                    PlayerMenuAction(
                        icon = MegaPlayerIcons.Outlined.Delete,
                        title = stringResource(Res.string.delete),
                        description = profile.name,
                        destructive = true,
                        onClick = { deletingProfile = profile },
                    )
                },
            ),
        )
    }
    PopupContent(pendingProfileChange) { action ->
        ConfirmEqualizerProfileChange(action = action, onDismiss = { pendingProfileChange = null })
    }
    PopupContent(deletingProfile) { profile ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            icon = { Icon(MegaPlayerIcons.Outlined.Delete, contentDescription = null) },
            text = { Text(stringResource(Res.string.metroeq_delete_profile_confirm, profile.name)) },
            destructive = true,
            confirmButton = {
                TextButton(
                    onClick = {
                        EqualizerProfiles.delete(profile.id)
                        deletingProfile = null
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}

/** Not an id of any profile. */
private const val OFF = ""

@Composable
private fun EqualizerWarning(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(horizontal = 8.dp),
    )
}

/** The sound of [profile] at a glance; flat and pale when the equalizer is off. */
@Composable
private fun BandBars(profile: EqualizerProfile?) {
    val colors = MaterialTheme.colorScheme
    val gains = profile?.bandsByFrequency?.map { it.value.gain } ?: List(SHOWN_BANDS) { 0.0 }
    val shown = if (gains.size <= SHOWN_BANDS) gains else List(SHOWN_BANDS) { gains[it * gains.size / SHOWN_BANDS] }
    SheetCard(Modifier.clearAndSetSemantics {}) {
        Row(
            Modifier.fillMaxWidth().height(96.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            shown.forEach { gain ->
                val level by animateFloatAsState(
                    (0.5 + gain / (2 * SHOWN_GAIN_DB)).toFloat().coerceIn(0.08f, 1f),
                    MaterialTheme.motionScheme.defaultSpatialSpec(),
                )
                Box(
                    Modifier
                        .width(18.dp)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(level.coerceIn(0f, 1f))
                            .background(if (profile == null) colors.outlineVariant else colors.primary, CircleShape),
                    )
                }
            }
        }
    }
}

private const val SHOWN_BANDS = 10
private const val SHOWN_GAIN_DB = 12.0

@Composable
internal fun ConfirmEqualizerProfileChange(
    action: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.metroeq_unsaved_changes)) },
        text = { Text(stringResource(Res.string.metroeq_switch_profile_confirm)) },
        confirmButton = {
            TextButton(
                onClick = {
                    EqualizerProfiles.activeProfile?.let { EqualizerProfiles.saveCurrent(it.name) }
                    onDismiss()
                    action()
                },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.cancel)) }
            TextButton(onClick = {
                onDismiss()
                action()
            }, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.metroeq_discard_changes)) }
        },
    )
}
