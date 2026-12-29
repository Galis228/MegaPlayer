package com.megaplayer.shared.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_account_description
import com.megaplayer.shared.generated.resources.settings_account_title
import com.megaplayer.shared.ui.components.focusOutline
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.segmentedGroupShape
import org.jetbrains.compose.resources.stringResource

/** The colour of the icon tiles; each group of the menu has its own. */
@Composable
internal fun settingsSectionTileColors(groupIndex: Int): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (groupIndex) {
        0 -> colors.primaryContainer to colors.onPrimaryContainer
        1 -> colors.tertiaryContainer to colors.onTertiaryContainer
        else -> colors.secondaryContainer to colors.onSecondaryContainer
    }
}

@Composable
internal fun SettingsSectionRow(
    page: SettingsPageRegistration,
    groupIndex: Int,
    index: Int,
    last: Boolean,
    onClick: () -> Unit,
    selected: Boolean? = null,
) {
    val (tile, onTile) = settingsSectionTileColors(groupIndex)
    SettingsHomeRow(
        title = page.title,
        summary = page.subtitle,
        first = index == 0,
        last = last,
        onClick = onClick,
        selected = selected,
    ) {
        Box(
            Modifier.size(46.dp).clip(if (index % 2 == 1) CircleShape else RoundedCornerShape(16.dp)).background(tile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(page.icon, null, tint = onTile, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
internal fun SettingsAccountCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = MegaPlayerIcons.Outlined.AccountCircle,
) {
    SettingsHomeRow(
        title = stringResource(Res.string.settings_account_title),
        summary = stringResource(Res.string.settings_account_description),
        first = true,
        last = true,
        onClick = onClick,
        modifier = modifier,
    ) {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(28.dp))
        }
    }
}

@Composable
private fun SettingsHomeRow(
    title: String,
    summary: String?,
    first: Boolean,
    last: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    leading: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = segmentedGroupShape(first, last, pressed, outer = 22.dp)
    val background by animateColorAsState(
        when {
            selected == true -> MaterialTheme.colorScheme.secondaryContainer
            pressed -> MaterialTheme.colorScheme.surfaceContainerHighest
            else -> MaterialTheme.colorScheme.settingsRowContainerColor()
        },
        label = "settingsHomeRow",
    )
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .clip(shape)
                .background(background)
                .focusOutline(shape)
                .selectable(
                    selected = selected == true,
                    interactionSource = interactionSource,
                    indication = ripple(enableFocusIndication = false),
                    role = if (selected == null) Role.Button else Role.Tab,
                    onClick = onClick,
                ).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            summary?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
