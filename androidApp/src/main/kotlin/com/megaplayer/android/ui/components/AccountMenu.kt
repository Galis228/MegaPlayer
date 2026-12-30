package com.megaplayer.android.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.megaplayer.shared.auth.AuthManager
import com.megaplayer.shared.ui.components.AccountSheet

@Composable
fun AccountMenu(
    onClose: () -> Unit,
    onNavigateToLogin: () -> Unit,
    onNavigateToTokenLogin: () -> Unit,
    onNavigateToSwitchChannel: () -> Unit,
    onNavigateToStatistics: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToVideos: () -> Unit,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val authManager = remember(context) { AuthManager() }
    AccountSheet(
        isSignedIn = authManager.isLoggedIn,
        accountName = authManager.accountName.takeIf { it.isNotBlank() },
        accountSubtitle =
            authManager.accountChannelHandle
                .ifBlank { authManager.accountEmail }
                .takeIf { it.isNotBlank() },
        accountImageUrl = authManager.accountThumbnail.takeIf { it.isNotBlank() },
        onDismiss = onClose,
        onSignIn = onNavigateToLogin,
        onTokenLogin = onNavigateToTokenLogin,
        onSwitchChannel = onNavigateToSwitchChannel,
        onNavigateToStatistics = onNavigateToStatistics,
        onNavigateToSettings = onNavigateToSettings,
        onNavigateToVideos = onNavigateToVideos,
        onLogout = onLogout,
    )
}
