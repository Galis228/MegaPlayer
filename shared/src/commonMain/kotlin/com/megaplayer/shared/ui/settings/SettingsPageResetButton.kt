@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.settings

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_page_reset
import com.megaplayer.shared.generated.resources.settings_page_reset_confirm
import com.megaplayer.shared.generated.resources.settings_page_reset_description
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsPageResetButton(
    page: SettingsPageId,
    host: SharedSettingsHost,
    onReset: () -> Unit,
) {
    if (!canResetSettingsPage(page)) return
    var confirming by remember(page) { mutableStateOf(false) }
    IconButton(onClick = { confirming = true }, shapes = IconButtonDefaults.shapes()) {
        Icon(MegaPlayerIcons.Outlined.Replay, stringResource(Res.string.settings_page_reset))
    }
    if (confirming) {
        SettingsConfirmDialog(
            title = stringResource(Res.string.settings_page_reset),
            message = stringResource(Res.string.settings_page_reset_description),
            confirmLabel = stringResource(Res.string.settings_page_reset_confirm),
            onConfirm = {
                resetSettingsPage(page, host)
                onReset()
            },
            onDismiss = { confirming = false },
            icon = MegaPlayerIcons.Outlined.RestartAlt,
            destructive = true,
        )
    }
}
