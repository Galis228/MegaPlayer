@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.BuildConfig
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.account_login_with_token
import com.megaplayer.shared.generated.resources.account_login_with_token_hint
import com.megaplayer.shared.generated.resources.account_logout_confirm
import com.megaplayer.shared.generated.resources.account_logout_message
import com.megaplayer.shared.generated.resources.account_menu_license
import com.megaplayer.shared.generated.resources.account_menu_title
import com.megaplayer.shared.generated.resources.account_menu_videos
import com.megaplayer.shared.generated.resources.account_sign_in
import com.megaplayer.shared.generated.resources.account_user_icon
import com.megaplayer.shared.generated.resources.action_logout
import com.megaplayer.shared.generated.resources.cancel
import com.megaplayer.shared.generated.resources.offline_mode
import com.megaplayer.shared.generated.resources.settings
import com.megaplayer.shared.generated.resources.statistics
import com.megaplayer.shared.generated.resources.switch_youtube_channel
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.AlertDialog
import com.megaplayer.shared.ui.components.images.AsyncImage
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.rememberCopyAppDiagnostics
import com.megaplayer.shared.ui.utils.toPolygonShape
import org.jetbrains.compose.resources.stringResource

private class AccountSheetDismissal {
    var visible by mutableStateOf(true)
        private set
    private var action: (() -> Unit)? = null

    fun dismiss(afterDismiss: () -> Unit = {}) {
        if (visible) {
            action = afterDismiss
            visible = false
        }
    }

    fun finish(onDismiss: () -> Unit) {
        onDismiss()
        action?.invoke()
    }
}

/** The menu behind the avatar. An action runs once the sheet is gone. */
@Composable
fun AccountSheet(
    onDismiss: () -> Unit,
    isSignedIn: Boolean,
    accountName: String?,
    accountSubtitle: String?,
    accountImageUrl: String?,
    onSignIn: () -> Unit,
    onTokenLogin: () -> Unit,
    onSwitchChannel: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToVideos: () -> Unit,
    onLogout: () -> Unit,
) {
    val dismissal = remember { AccountSheetDismissal() }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showOfflineModeDialog by remember { mutableStateOf(false) }

    PopupVisibility(dismissal.visible, onHidden = { dismissal.finish(onDismiss) }) {
        GroupSheet(
            onDismissRequest = { dismissal.dismiss() },
            title =
                if (isSignedIn) {
                    accountName?.takeIf { it.isNotBlank() } ?: stringResource(Res.string.account_user_icon)
                } else {
                    stringResource(Res.string.account_sign_in)
                },
            supportingText = accountSubtitle?.takeIf { isSignedIn },
            leading = { AccountAvatar(accountImageUrl.takeIf { isSignedIn }) },
        ) {
            PlayerMenuPrimaryActions(
                listOf(
                    PlayerMenuAction(MegaPlayerIcons.Outlined.BarChart, stringResource(Res.string.statistics)) {
                        dismissal.dismiss(onNavigateToStatistics)
                    },
                    PlayerMenuAction(MegaPlayerIcons.Outlined.SmartDisplay, stringResource(Res.string.account_menu_videos)) {
                        dismissal.dismiss(onNavigateToVideos)
                    },
                    PlayerMenuAction(MegaPlayerIcons.Outlined.Settings, stringResource(Res.string.settings)) {
                        dismissal.dismiss(onNavigateToSettings)
                    },
                ),
            )
            PlayerMenuActionGroup(
                listOf(
                    if (isSignedIn) {
                        PlayerMenuAction(
                            MegaPlayerIcons.Outlined.SwitchAccount,
                            stringResource(Res.string.switch_youtube_channel),
                            opensMenu = true,
                        ) { dismissal.dismiss(onSwitchChannel) }
                    } else {
                        PlayerMenuAction(
                            MegaPlayerIcons.AutoMirrored.Outlined.Login,
                            stringResource(Res.string.account_sign_in),
                            opensMenu = true,
                        ) { dismissal.dismiss(onSignIn) }
                    },
                    PlayerMenuAction(
                        MegaPlayerIcons.Outlined.Token,
                        stringResource(Res.string.account_login_with_token),
                        description = stringResource(Res.string.account_login_with_token_hint).takeIf { isSignedIn },
                        opensMenu = true,
                    ) { dismissal.dismiss(onTokenLogin) },
                    PlayerMenuAction(
                        MegaPlayerIcons.Outlined.CloudOff,
                        stringResource(Res.string.offline_mode),
                        value = stringResource(Settings.shared.offlineMode.label()),
                        opensMenu = true,
                    ) { showOfflineModeDialog = true },
                ),
            )
            if (isSignedIn) {
                PlayerMenuActionGroup(
                    listOf(
                        PlayerMenuAction(
                            MegaPlayerIcons.Outlined.Logout,
                            stringResource(Res.string.action_logout),
                            destructive = true,
                        ) { showLogoutDialog = true },
                    ),
                )
            }
            AccountSheetVersion(isSignedIn)
        }
    }

    PopupVisibility(visible = showOfflineModeDialog) {
        OfflineModeDialog(onDismiss = { showOfflineModeDialog = false })
    }
    PopupVisibility(visible = showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            icon = { Icon(MegaPlayerIcons.Outlined.Logout, contentDescription = null) },
            destructive = true,
            title = { Text(stringResource(Res.string.account_logout_confirm)) },
            text = { Text(stringResource(Res.string.account_logout_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    dismissal.dismiss(onLogout)
                }) { Text(stringResource(Res.string.action_logout)) }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}

@Composable
private fun AccountAvatar(imageUrl: String?) {
    val shape = MaterialShapes.Cookie9Sided.toPolygonShape()
    Box(
        modifier = Modifier.size(64.dp).clip(shape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl.isNullOrBlank()) {
            Icon(
                MegaPlayerIcons.Outlined.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(32.dp),
            )
        } else {
            AsyncImage(url = imageUrl, modifier = Modifier.size(56.dp).clip(shape), shape = shape)
        }
    }
}

/** The version of the app; a press copies the details for a bug report. */
@Composable
private fun AccountSheetVersion(isSignedIn: Boolean) {
    val copyDiagnostics = rememberCopyAppDiagnostics(isSignedIn = isSignedIn)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(Res.string.account_menu_title, BuildConfig.APP_VERSION),
            modifier = Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = copyDiagnostics).padding(12.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(Res.string.account_menu_license),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
