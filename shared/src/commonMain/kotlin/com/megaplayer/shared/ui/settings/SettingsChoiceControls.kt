@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.ui.haptics.rememberMegaPlayerHaptics

/** Longer lists, such as languages or interface sizes, stay in a menu. */
internal const val MAX_INLINE_CHOICES = 8

private val ChipShapes =
    ToggleButtonShapes(
        shape = RoundedCornerShape(12.dp),
        pressedShape = RoundedCornerShape(8.dp),
        checkedShape = RoundedCornerShape(22.dp),
    )

@Composable
internal fun SettingsChoiceChips(
    choices: List<SettingsChoice>,
    selectedId: String?,
    enabled: Boolean,
    onSelected: (String) -> Unit,
) {
    ChipFlow(choices, { it == selectedId }, Role.RadioButton, enabled, Modifier.selectableGroup()) { id, _ -> onSelected(id) }
}

/** Chips that are switched on and off independently. */
@Composable
internal fun SettingsToggleChips(
    choices: List<SettingsChoice>,
    selectedIds: Set<String>,
    enabled: Boolean = true,
    onToggle: (String, Boolean) -> Unit,
) {
    ChipFlow(choices, { it in selectedIds }, Role.Checkbox, enabled, Modifier, onToggle)
}

@Composable
private fun ChipFlow(
    choices: List<SettingsChoice>,
    isSelected: (String) -> Boolean,
    role: Role,
    enabled: Boolean,
    modifier: Modifier,
    onClick: (String, Boolean) -> Unit,
) {
    val haptics = rememberMegaPlayerHaptics()
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        choices.forEach { choice ->
            ToggleButton(
                checked = isSelected(choice.id),
                onCheckedChange = {
                    haptics.toggle(it)
                    onClick(choice.id, it)
                },
                enabled = enabled,
                shapes = ChipShapes,
                modifier = Modifier.heightIn(min = 48.dp).semantics { this.role = role },
            ) {
                Text(choice.label, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Choices that show what they look like. */
@Composable
internal fun SettingsChoiceThumbnails(
    choices: List<SettingsChoice>,
    selectedId: String?,
    enabled: Boolean,
    onSelected: (String) -> Unit,
) {
    val haptics = rememberMegaPlayerHaptics()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wanted = if (choices.size > 4) 3 else choices.size
        val minimumWidth = 76.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = ((maxWidth + 8.dp) / (minimumWidth + 8.dp)).toInt().coerceIn(1, wanted.coerceAtLeast(1))
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { choice ->
                        val selected = choice.id == selectedId
                        Column(
                            Modifier
                                .weight(1f)
                                .selectable(selected, enabled = enabled, role = Role.RadioButton) {
                                    haptics.toggle(true)
                                    onSelected(choice.id)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().height(64.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border =
                                    BorderStroke(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                            ) {
                                Box(Modifier.padding(6.dp), contentAlignment = Alignment.Center) { choice.preview?.invoke() }
                            }
                            Text(
                                choice.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                        }
                    }
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}
