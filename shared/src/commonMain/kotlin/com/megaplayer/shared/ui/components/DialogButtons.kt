@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp

/** What a button of a sheet does. The buttons there look by their meaning, whichever kind the caller took. */
internal enum class DialogAction { Dismiss, Confirm, Destroy }

internal val LocalDialogAction = staticCompositionLocalOf<DialogAction?> { null }

@Composable
internal fun DialogPill(
    action: DialogAction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = PressedControl(modifier, enabled) { pressed ->
    val colors = MaterialTheme.colorScheme
    MaterialButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        modifier = pressed.heightIn(min = 52.dp).focusOutline(CircleShape),
        enabled = enabled,
        colors =
            when (action) {
                DialogAction.Dismiss -> ButtonDefaults.buttonColors(colors.secondaryContainer, colors.onSecondaryContainer)
                DialogAction.Confirm -> ButtonDefaults.buttonColors()
                DialogAction.Destroy -> ButtonDefaults.buttonColors(colors.error, colors.onError)
            },
        elevation = null,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        content = content,
    )
}

/** Two answers share the width while their labels fit on a line; otherwise all stand one above the other, the main one on top. */
@Composable
internal fun DialogButtons(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(content, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val width = constraints.maxWidth
        val count = measurables.size
        if (count == 0) return@Layout layout(width, 0) {}
        val share = (width - gap * (count - 1)) / count
        val inRow = count <= 2 && measurables.all { it.maxIntrinsicWidth(constraints.maxHeight) <= share }
        val cell = if (inRow) share else width
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = cell, maxWidth = cell, minHeight = 0)) }
        if (inRow) {
            layout(width, placeables.maxOf { it.height }) {
                placeables.forEachIndexed { index, placeable -> placeable.placeRelative(index * (share + gap), 0) }
            }
        } else {
            layout(width, placeables.sumOf { it.height } + gap * (count - 1)) {
                var y = 0
                placeables.asReversed().forEach { placeable ->
                    placeable.placeRelative(0, y)
                    y += placeable.height + gap
                }
            }
        }
    }
}
