package com.megaplayer.android.ui.screens.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.megaplayer.android.update.AppUpdateManager
import com.megaplayer.android.utils.startActivitySafely
import com.megaplayer.android.youtube.download.YouTubeDownloads
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_download_videos_wifi
import com.megaplayer.shared.generated.resources.settings_download_videos_wifi_description
import com.megaplayer.shared.generated.resources.updates_auto_check
import com.megaplayer.shared.generated.resources.updates_auto_install
import com.megaplayer.shared.generated.resources.updates_auto_install_desc
import com.megaplayer.shared.generated.resources.updates_notifications
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.settings.SettingsGroupRegistryBuilder
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsGroupRegistryBuilder.videoDownloadSettings() {
    switch(
        id = "downloadVideosOnlyOnWifi",
        title = stringResource(Res.string.settings_download_videos_wifi),
        description = stringResource(Res.string.settings_download_videos_wifi_description),
        checked = YouTubeDownloads.onlyWiFi,
    ) { YouTubeDownloads.allowOnlyWiFi(it) }
}

@Composable
internal fun SettingsGroupRegistryBuilder.appUpdateSettings() {
    val context = LocalContext.current
    val settings = Settings.shared
    var notificationsAllowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var canAutoInstall by remember { mutableStateOf(AppUpdateManager.canInstallWithoutPrompt(context)) }
    LifecycleResumeEffect(context) {
        notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        canAutoInstall = AppUpdateManager.canInstallWithoutPrompt(context)
        onPauseOrDispose { }
    }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            settings.updateNotifications = granted
            notificationsAllowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    switch(
        id = "checkForUpdates",
        title = stringResource(Res.string.updates_auto_check),
        checked = settings.checkForUpdates,
    ) { settings.checkForUpdates = it }
    switch(
        id = "autoInstallUpdates",
        title = stringResource(Res.string.updates_auto_install),
        description = stringResource(Res.string.updates_auto_install_desc),
        checked = settings.autoInstallUpdates && canAutoInstall,
        enabled = canAutoInstall,
    ) { settings.autoInstallUpdates = it }
    switch(
        id = "updateNotifications",
        title = stringResource(Res.string.updates_notifications),
        checked = settings.updateNotifications && notificationsAllowed,
    ) { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (enabled && !notificationsAllowed) {
            settings.updateNotifications = true
            context.startActivitySafely(appNotificationSettingsIntent(context))
        } else {
            settings.updateNotifications = enabled
        }
    }
}
