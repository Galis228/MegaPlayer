package com.megaplayer.android.youtube

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.CancellationException

internal const val SPONSORS_ONLY_MESSAGE = "Это видео только для спонсоров канала. Без спонсорства YouTube его не показывает."

private val GreenOnLight = Color(0xFF107516)
internal val GreenOnDark = Color(0xFF6BD47A)

/** The green star YouTube puts by videos that only paying members of a channel can watch. */
@Composable
internal fun SponsorsOnlyLabel(
    modifier: Modifier = Modifier,
    color: Color = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) GreenOnDark else GreenOnLight,
) {
    Row(modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        // The text next to it is read aloud.
        Icon(MegaPlayerIcons.Filled.Star, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Text(
            "Только для спонсоров",
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

/** Whether [videoId] did not open because the viewer does not sponsor its channel. Asked only after it has [failed]. */
@Composable
internal fun rememberSponsorsOnly(
    videoId: String?,
    failed: Boolean,
): Boolean {
    var sponsorsOnly by remember(videoId) { mutableStateOf(false) }
    LaunchedEffect(videoId, failed) {
        if (videoId == null || !failed) return@LaunchedEffect
        sponsorsOnly =
            try {
                YouTubeApi.isForSponsorsOnly(videoId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
    }
    return sponsorsOnly
}
