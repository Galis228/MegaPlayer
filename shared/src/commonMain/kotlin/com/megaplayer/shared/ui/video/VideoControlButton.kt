package com.megaplayer.shared.ui.video

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import com.megaplayer.shared.settings.VideoButton
import com.megaplayer.shared.settings.VideoButtonLook
import com.megaplayer.shared.settings.VideoButtonRow
import com.megaplayer.shared.settings.usualIconSize
import com.megaplayer.shared.settings.usualSize
import com.megaplayer.shared.ui.components.FilledIconButton
import com.megaplayer.shared.ui.components.IconButton

/**
 * A button over a video, with the look that was chosen for it. [size] is what its place in the layout gives it.
 * [content] replaces the icon and gets the size that the icon would have.
 */
@Composable
fun VideoControlButton(
    button: VideoButton,
    look: VideoButtonLook,
    size: Dp,
    description: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.White,
    compact: Boolean = false,
    icon: ImageVector = button.icon(look.icon, compact),
    content: (@Composable (iconSize: Dp) -> Unit)? = null,
    onClick: () -> Unit,
) {
    val iconSize = size * (button.usualIconSize(compact) / button.usualSize(compact))
    val place =
        modifier
            .size(size)
            .graphicsLayer { alpha = look.opacityPercent / 100f }
    when {
        button == VideoButton.PLAY -> {
            FilledIconButton(onClick = onClick, enabled = enabled, modifier = place) {
                if (content != null) content(iconSize) else Icon(icon, description, Modifier.size(iconSize))
            }
        }

        button.row == VideoButtonRow.CENTER -> {
            IconButton(
                onClick = onClick,
                enabled = enabled,
                modifier = place,
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.3f),
                        contentColor = tint,
                        disabledContentColor = tint.copy(alpha = 0.3f),
                    ),
            ) { Icon(icon, description, Modifier.size(iconSize)) }
        }

        else -> {
            IconButton(onClick = onClick, enabled = enabled, modifier = place) {
                Icon(icon, description, Modifier.size(iconSize), tint = tint)
            }
        }
    }
}
