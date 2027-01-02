package com.megaplayer.android.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS
import android.provider.Settings.EXTRA_APP_PACKAGE
import android.provider.Settings.EXTRA_CHANNEL_ID
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.megaplayer.android.utils.startActivitySafely
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.notifications.NewVideoNotifier
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_notifications_enabled
import com.megaplayer.shared.generated.resources.settings_notifications_enabled_desc
import com.megaplayer.shared.generated.resources.settings_notifications_sign_in
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.settings.SettingsGroupRegistryBuilder
import org.jetbrains.compose.resources.stringResource

/** The main switch asks for the permission Android 13 wants, and shows as off while Android does not let anything through. */
@Composable
internal fun SettingsGroupRegistryBuilder.videoNotificationSettings() {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val settings = Settings.shared
    var allowed by remember { mutableStateOf(NewVideoNotifier.isAllowed(context)) }
    LifecycleResumeEffect(context) {
        allowed = NewVideoNotifier.isAllowed(context)
        onPauseOrDispose { }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            allowed = NewVideoNotifier.isAllowed(context)
            // Android no longer asks after two refusals, so the way left is its own settings.
            val asksNoMore =
                !granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
            settings.videoNotifications = granted || asksNoMore
            if (asksNoMore) {
                context.startActivitySafely(appNotificationSettingsIntent(context))
            } else if (granted && !allowed) {
                openNewVideoChannel(context)
            }
        }
    val signedIn = YouTubeAccount.isSignedIn
    mainSwitch(
        id = "videoNotifications",
        title = stringResource(Res.string.settings_notifications_enabled),
        description =
            stringResource(if (signedIn) Res.string.settings_notifications_enabled_desc else Res.string.settings_notifications_sign_in),
        checked = settings.videoNotifications && allowed && signedIn,
        enabled = signedIn,
    ) { enabled ->
        when {
            !enabled -> {
                settings.videoNotifications = false
            }

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            else -> {
                settings.videoNotifications = true
                if (!allowed) context.startActivitySafely(appNotificationSettingsIntent(context))
            }
        }
    }
}

/** Sound, vibration and the look on the lock screen are chosen in the settings of Android. */
internal fun openNewVideoChannel(context: Context) {
    NewVideoNotifier.ensureChannel(context)
    context.startActivitySafely(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(EXTRA_APP_PACKAGE, context.packageName)
                .putExtra(EXTRA_CHANNEL_ID, NewVideoNotifier.CHANNEL)
        } else {
            appNotificationSettingsIntent(context)
        },
    )
}
