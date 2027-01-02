package com.megaplayer.shared.ui.settings

import androidx.compose.runtime.Composable
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_notifications_enabled
import com.megaplayer.shared.generated.resources.settings_notifications_enabled_desc
import com.megaplayer.shared.generated.resources.settings_notifications_group_check
import com.megaplayer.shared.generated.resources.settings_notifications_group_look
import com.megaplayer.shared.generated.resources.settings_notifications_group_main
import com.megaplayer.shared.generated.resources.settings_notifications_hours
import com.megaplayer.shared.generated.resources.settings_notifications_interval
import com.megaplayer.shared.generated.resources.settings_notifications_interval_desc
import com.megaplayer.shared.generated.resources.settings_notifications_minutes
import com.megaplayer.shared.generated.resources.settings_notifications_quiet
import com.megaplayer.shared.generated.resources.settings_notifications_quiet_desc
import com.megaplayer.shared.generated.resources.settings_notifications_quiet_end
import com.megaplayer.shared.generated.resources.settings_notifications_quiet_start
import com.megaplayer.shared.generated.resources.settings_notifications_quiet_title
import com.megaplayer.shared.generated.resources.settings_notifications_subtitle
import com.megaplayer.shared.generated.resources.settings_notifications_system
import com.megaplayer.shared.generated.resources.settings_notifications_thumbnail
import com.megaplayer.shared.generated.resources.settings_notifications_title
import com.megaplayer.shared.generated.resources.settings_notifications_wifi
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

private val intervals = listOf(15, 30, 60, 180)

@Composable
internal fun SettingsUiRegistryBuilder.registerNotificationSettings(host: SharedSettingsHost) {
    val settings = Settings.shared
    val hours = (0..23).map { SettingsChoice(it.toString(), clockHour(it)) }
    page(
        id = SettingsPageId.NOTIFICATIONS,
        title = stringResource(Res.string.settings_notifications_title),
        subtitle = stringResource(Res.string.settings_notifications_subtitle),
        icon = MegaPlayerIcons.Outlined.NotificationsNone,
        tone = SettingsTone.ORANGE,
        preview = { NotificationSettingsPreview(it) },
    ) {
        // Alone in its group: the rest of the page is hidden while it is off.
        group("videoNotifications", stringResource(Res.string.settings_notifications_group_main)) {
            val own = host.notificationSettings
            if (own != null) {
                own()
            } else {
                mainSwitch(
                    id = "videoNotifications",
                    title = stringResource(Res.string.settings_notifications_enabled),
                    description = stringResource(Res.string.settings_notifications_enabled_desc),
                    checked = settings.videoNotifications,
                ) { settings.videoNotifications = it }
            }
        }
        group("videoNotificationsCheck", stringResource(Res.string.settings_notifications_group_check)) {
            valueChoice(
                id = "videoNotificationsIntervalMinutes",
                title = stringResource(Res.string.settings_notifications_interval),
                description = stringResource(Res.string.settings_notifications_interval_desc),
                choices = intervals.map { SettingsChoice(it.toString(), intervalLabel(it)) },
                selected = settings.videoNotificationsIntervalMinutes.toString(),
            ) { settings.videoNotificationsIntervalMinutes = it.toInt() }
            switch(
                id = "videoNotificationsOnlyWifi",
                title = stringResource(Res.string.settings_notifications_wifi),
                checked = settings.videoNotificationsOnlyWifi,
            ) { settings.videoNotificationsOnlyWifi = it }
        }
        group("videoNotificationsQuiet", stringResource(Res.string.settings_notifications_quiet)) {
            val quiet = settings.videoNotificationsQuietHours
            switch(
                id = "videoNotificationsQuietHours",
                title = stringResource(Res.string.settings_notifications_quiet_title),
                description = stringResource(Res.string.settings_notifications_quiet_desc),
                checked = quiet,
            ) { settings.videoNotificationsQuietHours = it }
            valueChoice(
                id = "videoNotificationsQuietStartHour",
                title = stringResource(Res.string.settings_notifications_quiet_start),
                choices = hours,
                selected = settings.videoNotificationsQuietStartHour.toString(),
                enabled = quiet,
            ) { settings.videoNotificationsQuietStartHour = it.toInt() }
            valueChoice(
                id = "videoNotificationsQuietEndHour",
                title = stringResource(Res.string.settings_notifications_quiet_end),
                choices = hours,
                selected = settings.videoNotificationsQuietEndHour.toString(),
                enabled = quiet,
            ) { settings.videoNotificationsQuietEndHour = it.toInt() }
        }
        group("videoNotificationsLook", stringResource(Res.string.settings_notifications_group_look)) {
            switch(
                id = "videoNotificationsThumbnail",
                title = stringResource(Res.string.settings_notifications_thumbnail),
                checked = settings.videoNotificationsThumbnail,
            ) { settings.videoNotificationsThumbnail = it }
            host.onOpenNotificationChannel?.let { open ->
                action(
                    id = "videoNotificationsSystem",
                    title = stringResource(Res.string.settings_notifications_system),
                    onClick = open,
                )
            }
        }
    }
}

@Composable
internal fun intervalLabel(minutes: Int): String =
    if (minutes < 60) {
        stringResource(Res.string.settings_notifications_minutes, minutes)
    } else {
        stringResource(Res.string.settings_notifications_hours, minutes / 60)
    }

internal fun clockHour(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"
