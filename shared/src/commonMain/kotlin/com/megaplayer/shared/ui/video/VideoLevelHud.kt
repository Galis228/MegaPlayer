package com.megaplayer.shared.ui.video

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.gestures_zone_brightness
import com.megaplayer.shared.generated.resources.gestures_zone_volume
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.VideoLevelHudPlace
import com.megaplayer.shared.settings.VideoLevelHudSize
import com.megaplayer.shared.settings.VideoLevelHudStyle
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.settings.GestureIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private class HudMeasures(
    val icon: Dp,
    val text: TextUnit,
    val bar: Dp,
    val sides: Dp,
    val ends: Dp,
)

private val VideoLevelHudSize.measures: HudMeasures
    get() =
        when (this) {
            VideoLevelHudSize.SMALL -> HudMeasures(icon = 16.dp, text = 12.sp, bar = 64.dp, sides = 10.dp, ends = 5.dp)
            VideoLevelHudSize.MEDIUM -> HudMeasures(icon = 20.dp, text = 14.sp, bar = 96.dp, sides = 14.dp, ends = 8.dp)
            VideoLevelHudSize.LARGE -> HudMeasures(icon = 26.dp, text = 18.sp, bar = 140.dp, sides = 20.dp, ends = 14.dp)
        }

/** The level of the brightness or the volume while a finger changes it, as chosen in the settings. */
@Composable
fun VideoLevelHud(
    brightness: Boolean,
    value: Float,
    modifier: Modifier = Modifier,
) {
    val settings = Settings.shared
    val measures = settings.videoLevelHudSize.measures
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = settings.videoLevelHudOpacity.coerceIn(0, 100) / 100f),
        contentColor = Color.White,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(measures.sides * 0.6f),
            modifier = Modifier.padding(horizontal = measures.sides, vertical = measures.ends),
        ) {
            Icon(
                when {
                    brightness -> GestureIcons.Sun
                    value <= 0f -> MegaPlayerIcons.AutoMirrored.Filled.VolumeOff
                    else -> MegaPlayerIcons.AutoMirrored.Filled.VolumeUp
                },
                contentDescription =
                    stringResource(if (brightness) Res.string.gestures_zone_brightness else Res.string.gestures_zone_volume),
                modifier = Modifier.size(measures.icon),
            )
            if (settings.videoLevelHudStyle == VideoLevelHudStyle.BAR) {
                LinearProgressIndicator(
                    progress = { value },
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {},
                    modifier = Modifier.width(measures.bar).height(4.dp),
                )
            }
            Text(
                "${(value * 100).roundToInt()}%",
                fontSize = measures.text,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.End,
                maxLines = 1,
                // The sign keeps its place while the number gets longer.
                modifier = Modifier.widthIn(min = with(LocalDensity.current) { (measures.text * 2.7f).toDp() }),
            )
        }
    }
}

/** [VideoLevelHud] at the chosen place over the picture. [left] is the side of the finger, [top] the free space at the top. */
@Composable
fun PlacedVideoLevelHud(
    brightness: Boolean,
    value: Float,
    left: Boolean,
    top: Dp,
    modifier: Modifier = Modifier,
) {
    val settings = Settings.shared
    val place = settings.videoLevelHudPlace
    BoxWithConstraints(
        modifier,
        contentAlignment =
            when (place) {
                VideoLevelHudPlace.TOP -> Alignment.TopCenter
                VideoLevelHudPlace.EDGE -> if (left) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight
                VideoLevelHudPlace.CENTER -> Alignment.Center
            },
    ) {
        // Beside the finger and not under it, but still on its half of the picture.
        val side = maxWidth * (settings.videoLevelZoneWidthPercent.coerceIn(0, 25) / 100f)
        VideoLevelHud(
            brightness,
            value,
            when (place) {
                VideoLevelHudPlace.TOP -> Modifier.padding(top = top)
                VideoLevelHudPlace.EDGE -> if (left) Modifier.absolutePadding(left = side) else Modifier.absolutePadding(right = side)
                VideoLevelHudPlace.CENTER -> Modifier
            },
        )
    }
}
