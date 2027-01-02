package com.megaplayer.shared.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.settings_notifications_preview_channel
import com.megaplayer.shared.generated.resources.settings_notifications_preview_every
import com.megaplayer.shared.generated.resources.settings_notifications_preview_off
import com.megaplayer.shared.generated.resources.settings_notifications_preview_quiet
import com.megaplayer.shared.generated.resources.settings_notifications_preview_text
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource

/** A notification as it comes with the chosen settings. */
@Composable
internal fun NotificationSettingsPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val on = settings.videoNotifications
    val colors = MaterialTheme.colorScheme
    val state =
        if (on) {
            val interval = intervalLabel(settings.videoNotificationsIntervalMinutes)
            val every = stringResource(Res.string.settings_notifications_preview_every, interval)
            if (settings.videoNotificationsQuietHours) {
                val start = clockHour(settings.videoNotificationsQuietStartHour)
                val end = clockHour(settings.videoNotificationsQuietEndHour)
                "$every · ${stringResource(Res.string.settings_notifications_preview_quiet, start, end)}"
            } else {
                every
            }
        } else {
            stringResource(Res.string.settings_notifications_preview_off)
        }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier
                .fillMaxWidth()
                .alpha(if (on) 1f else 0.5f)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surfaceContainerHighest)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(MegaPlayerIcons.Filled.PlayArrow, contentDescription = null, tint = colors.onPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(Res.string.settings_notifications_preview_channel),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(Res.string.settings_notifications_preview_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            AnimatedVisibility(settings.videoNotificationsThumbnail) {
                Canvas(
                    Modifier
                        .padding(top = 12.dp)
                        .fillMaxWidth()
                        .height(88.dp)
                        .clip(RoundedCornerShape(12.dp)),
                ) { drawSampleScene() }
            }
        }
        Text(
            state,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
