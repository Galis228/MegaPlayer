/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.desktop.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.megaplayer.desktop.state.app.AppState
import com.megaplayer.desktop.state.app.UiState
import com.megaplayer.desktop.state.playback.ListenTogetherState
import com.megaplayer.shared.ui.components.Dialog
import com.megaplayer.shared.ui.settings.SettingsPlatform
import com.megaplayer.shared.ui.settings.SharedIntegrationsHost
import com.megaplayer.shared.ui.settings.SharedIntegrationsScreen
import com.megaplayer.shared.utils.openUrl

@Composable
fun IntegrationsOverlay(colorScheme: ColorScheme) {
    val close = {
        UiState.showIntegrationsSettings = false
        UiState.integrationsInitialPage = null
    }

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Card(
            modifier =
                Modifier
                    .padding(16.dp)
                    .widthIn(max = 1180.dp)
                    .fillMaxWidth()
                    .heightIn(max = 800.dp)
                    .fillMaxHeight(),
            shape = RoundedCornerShape(32.dp),
            colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            SharedIntegrationsScreen(
                host =
                    SharedIntegrationsHost(
                        platform = SettingsPlatform.DESKTOP,
                        onClose = close,
                        initialPage = UiState.integrationsInitialPage,
                        deviceConnect = rememberDeviceConnectSettingsHost(),
                        listenTogetherManager = ListenTogetherState.listenTogetherManager,
                        onOpenUrl = ::openUrl,
                        onCopyText = { _, text -> AppState.copyToClipboard(text) },
                    ),
            )
        }
    }
}
