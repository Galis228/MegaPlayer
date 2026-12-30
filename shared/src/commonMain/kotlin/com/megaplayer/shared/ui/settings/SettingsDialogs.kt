/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@file:Suppress("FunctionName", "ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.Button
import com.megaplayer.shared.ui.components.GroupSheet
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.components.SheetButtons
import com.megaplayer.shared.ui.components.SheetSlider
import com.megaplayer.shared.ui.components.TextButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.cancel
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun SettingsSliderDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val initial = item.sliderValue ?: return
    val range = item.sliderRange ?: return
    var value by remember(item.id, initial) { mutableStateOf(initial) }
    // The slider has the title, so the sheet does not repeat it.
    GroupSheet(onDismiss, title = null) {
        item.sliderPreview?.invoke(value)
        SheetSlider(
            title = item.title,
            valueText = item.sliderValueFormatter?.invoke(value) ?: value.roundToInt().toString(),
            value = value,
            range = range,
            steps = item.sliderSteps,
        ) { value = it }
        SheetButtons(
            confirmText = stringResource(Res.string.done),
            onConfirm = {
                item.onSliderChanged?.invoke(value)
                onSettingValueChanged()
                onDismiss()
            },
            dismissText = stringResource(Res.string.cancel),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun SettingsTextDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    val textFieldState = remember(item.id, item.textValue) { TextFieldState(item.textValue.orEmpty()) }
    val error = item.textError?.invoke(textFieldState.text.toString())
    var secretVisible by remember(item.id) { mutableStateOf(false) }
    GroupSheet(onDismiss, title = item.title) {
        if (item.secret) {
            OutlinedSecureTextField(
                state = textFieldState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = item.textPlaceholder?.let { placeholder -> ({ Text(placeholder) }) },
                textObfuscationMode = if (secretVisible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
                trailingIcon = {
                    IconButton(onClick = { secretVisible = !secretVisible }, shapes = IconButtonDefaults.shapes()) {
                        Icon(
                            imageVector =
                                if (secretVisible) MegaPlayerIcons.Filled.VisibilityOff else MegaPlayerIcons.Filled.Visibility,
                            contentDescription =
                                stringResource(
                                    if (secretVisible) Res.string.settings_hide_secret else Res.string.settings_show_secret,
                                ),
                        )
                    }
                },
            )
        } else {
            OutlinedTextField(
                state = textFieldState,
                modifier = Modifier.fillMaxWidth(),
                isError = error != null,
                supportingText = error?.let { message -> ({ Text(message) }) },
                placeholder = item.textPlaceholder?.let { placeholder -> ({ Text(placeholder) }) },
                lineLimits =
                    if (item.multiline) {
                        TextFieldLineLimits.MultiLine(
                            minHeightInLines = 4,
                            maxHeightInLines = 12,
                        )
                    } else {
                        TextFieldLineLimits.SingleLine
                    },
            )
        }
        SheetButtons(
            confirmText = stringResource(Res.string.done),
            onConfirm = {
                item.onTextChanged?.invoke(textFieldState.text.toString())
                onSettingValueChanged()
                onDismiss()
            },
            confirmEnabled = error == null,
            dismissText = stringResource(Res.string.cancel),
            onDismiss = onDismiss,
        )
    }
}

@Composable
internal fun SettingsConfirmationDialog(
    item: SettingsItemRegistration,
    onDismiss: () -> Unit,
    onSettingValueChanged: () -> Unit,
) {
    SettingsConfirmDialog(
        title = item.title,
        message = item.confirmationMessage,
        confirmLabel = item.valueLabel ?: stringResource(Res.string.clear),
        onConfirm = {
            item.onClick?.invoke()
            onSettingValueChanged()
        },
        onDismiss = onDismiss,
        icon = MegaPlayerIcons.Outlined.Delete,
        destructive = true,
    )
}

@Composable
internal fun SettingsConfirmDialog(
    title: String,
    message: String?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, contentDescription = null) },
        destructive = destructive,
        title = { Text(title) },
        text = message?.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        confirmButton = {
            Button(onClick = {
                onConfirm()
                onDismiss()
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}
