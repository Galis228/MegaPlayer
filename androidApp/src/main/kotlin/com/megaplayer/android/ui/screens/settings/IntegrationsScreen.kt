/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.megaplayer.android.ui.screens.settings

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import com.megaplayer.android.LocalMiniPlayerBottomInset
import com.megaplayer.android.utils.copyToClipboard
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.copied
import com.megaplayer.shared.ui.settings.SettingsPageId
import com.megaplayer.shared.ui.settings.SettingsPlatform
import com.megaplayer.shared.ui.settings.SharedIntegrationsHost
import com.megaplayer.shared.ui.settings.SharedIntegrationsScreen
import org.jetbrains.compose.resources.stringResource

@Composable
fun IntegrationsScreen(
    onNavigateBack: () -> Unit,
    initialPage: SettingsPageId? = null,
) {
    val copiedMessage = stringResource(Res.string.copied)
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    SharedIntegrationsScreen(
        host =
            SharedIntegrationsHost(
                platform = SettingsPlatform.ANDROID,
                onClose = onNavigateBack,
                bottomContentPadding = LocalMiniPlayerBottomInset.current,
                initialPage = initialPage,
                onOpenUrl = { url -> val _ = runCatching { uriHandler.openUri(url) } },
                onCopyText = { label, text -> context.copyToClipboard(label, text, copiedMessage) },
                onMessage = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() },
                carLightsSettings = carLightsSettings(),
            ),
    )
}
