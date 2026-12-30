package com.megaplayer.shared.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.megaplayer.shared.ui.components.ChoiceSheet
import com.megaplayer.shared.ui.components.SheetChoice
import com.megaplayer.shared.ui.haptics.HapticEvent
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics

@Composable
fun <T> ExpressiveSelectionMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    options: List<T>,
    selectedOption: T?,
    onOptionSelected: (T) -> Unit,
    optionLabel: @Composable (T) -> String,
    title: String? = null,
    icon: ImageVector? = null,
    optionIcon: (@Composable (T) -> Unit)? = null,
    optionSupportingText: (@Composable (T) -> String?)? = null,
    optionEnabled: (T) -> Boolean = { true },
) {
    val haptic = rememberMegaPlayerHaptics()
    ChoiceSheet(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        title = title,
        icon = icon,
        options =
            options.map { option ->
                SheetChoice(
                    value = option,
                    title = optionLabel(option),
                    description = optionSupportingText?.invoke(option),
                    enabled = optionEnabled(option),
                    leading = optionIcon?.let { { it(option) } },
                )
            },
        selected = selectedOption,
    ) {
        haptic.perform(HapticEvent.PRESS)
        onOptionSelected(it)
    }
}
