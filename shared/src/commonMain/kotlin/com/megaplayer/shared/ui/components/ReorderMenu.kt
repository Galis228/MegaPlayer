@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.move_down
import com.megaplayer.shared.generated.resources.move_to_bottom
import com.megaplayer.shared.generated.resources.move_to_top
import com.megaplayer.shared.generated.resources.move_up
import com.megaplayer.shared.generated.resources.playlist_reorder
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ReorderMenu(
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    modifier: Modifier = Modifier,
    dragHandleModifier: Modifier = Modifier,
    onMoveToTop: (() -> Unit)? = null,
    onMoveToBottom: (() -> Unit)? = null,
    onArtwork: Boolean = false,
    expandedState: MutableState<Boolean> = remember { mutableStateOf(false) },
) {
    var expanded by expandedState
    Box(modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.focusOutline(CircleShape).then(dragHandleModifier),
            shapes = IconButtonDefaults.shapes(),
            colors =
                if (onArtwork) {
                    IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                } else {
                    IconButtonDefaults.iconButtonColors()
                },
        ) {
            Icon(
                MegaPlayerIcons.Outlined.DragIndicator,
                stringResource(Res.string.playlist_reorder),
            )
        }
        MenuSheet(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            title = stringResource(Res.string.playlist_reorder),
            icon = MegaPlayerIcons.Outlined.SwapVert,
            groups =
                listOf(
                    listOf(
                        moveAction(MegaPlayerIcons.Outlined.VerticalAlignTop, Res.string.move_to_top, onMoveToTop),
                        moveAction(MegaPlayerIcons.Outlined.KeyboardArrowUp, Res.string.move_up, onMoveUp),
                        moveAction(MegaPlayerIcons.Outlined.KeyboardArrowDown, Res.string.move_down, onMoveDown),
                        moveAction(MegaPlayerIcons.Outlined.VerticalAlignBottom, Res.string.move_to_bottom, onMoveToBottom),
                    ),
                ),
        )
    }
}

@Composable
private fun moveAction(
    icon: ImageVector,
    title: StringResource,
    onMove: (() -> Unit)?,
) = PlayerMenuAction(icon, stringResource(title), enabled = onMove != null) { onMove?.invoke() }
