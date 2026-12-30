@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)
@file:Suppress("ktlint:standard:no-wildcard-imports")

package com.megaplayer.shared.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.*
import com.megaplayer.shared.settings.GridItemSize
import com.megaplayer.shared.settings.PlayerBackgroundStyle
import com.megaplayer.shared.settings.PlayerThumbnailStyle
import com.megaplayer.shared.settings.PlayerType
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.rememberFileSizeFormatter
import com.megaplayer.shared.ui.utils.toPolygonShape
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The box every live example sits in. Its contents only illustrate the controls below, so screen readers skip them. */
@Composable
internal fun SettingsPreviewFrame(
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    Surface(
        modifier = modifier.fillMaxWidth().height(height).clearAndSetSemantics {},
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        // The frame keeps its height, so its texts cannot follow the largest fonts.
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.15f)),
            content = content,
        )
    }
}

@Composable
private fun PreviewArtwork(
    size: Dp,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(MegaPlayerIcons.Outlined.MusicNote, null, tint = colors.onPrimary, modifier = Modifier.size(size * 0.45f))
    }
}

@Composable
private fun PreviewIconButton(
    icon: ImageVector,
    size: Dp,
    shape: Shape,
    container: Color,
    content: Color,
) {
    Box(Modifier.size(size).clip(shape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = content, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
internal fun AppearancePreview(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val titleLines = if (Settings.shared.multilineSongTitles) 2 else 1
    SettingsPreviewFrame(204.dp, modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Res.string.settings_preview_chip_all,
                    Res.string.settings_preview_chip_energy,
                    Res.string.settings_preview_chip_calm,
                ).forEachIndexed { index, label ->
                    Text(
                        stringResource(label),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        color = if (index == 0) colors.onPrimary else colors.onSurfaceVariant,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(if (index == 0) 16.dp else 10.dp))
                                .background(if (index == 0) colors.primary else colors.surfaceContainerHigh)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PreviewArtwork(48.dp, RoundedCornerShape(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.settings_preview_song), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    Text(
                        stringResource(Res.string.settings_preview_artist),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Icon(MegaPlayerIcons.Filled.Favorite, null, tint = colors.primary)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.primaryContainer)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PreviewArtwork(44.dp, MaterialShapes.Cookie9Sided.toPolygonShape())
                Text(
                    stringResource(Res.string.settings_preview_long_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onPrimaryContainer,
                    maxLines = titleLines,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                PreviewIconButton(MegaPlayerIcons.Filled.PlayArrow, 44.dp, CircleShape, colors.primary, colors.onPrimary)
            }
        }
    }
}

@Composable
internal fun PlayerPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    val background =
        when (settings.playerBackgroundStyle) {
            PlayerBackgroundStyle.SOLID -> {
                Brush.verticalGradient(listOf(colors.surfaceContainer, colors.surfaceContainer))
            }

            PlayerBackgroundStyle.BLURRED_ARTWORK -> {
                Brush.linearGradient(listOf(colors.primaryContainer, colors.tertiaryContainer))
            }

            PlayerBackgroundStyle.GRADIENT, PlayerBackgroundStyle.ANIMATED_GRADIENT -> {
                Brush.verticalGradient(listOf(colors.primaryContainer, colors.surfaceContainerLow))
            }

            PlayerBackgroundStyle.LIQUID -> {
                Brush.radialGradient(listOf(colors.tertiaryContainer, colors.primaryContainer, colors.surfaceContainerLow))
            }
        }
    val fullscreen = settings.playerThumbnailStyle == PlayerThumbnailStyle.FULLSCREEN
    SettingsPreviewFrame(264.dp, modifier) {
        Box(Modifier.background(background)) {
            if (fullscreen) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .background(Brush.verticalGradient(listOf(colors.primary.copy(alpha = 0.55f), Color.Transparent))),
                )
            }
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!fullscreen) {
                        PreviewArtwork(
                            72.dp,
                            when (settings.playerType) {
                                PlayerType.MODERN -> RoundedCornerShape(18.dp)
                                PlayerType.VINTAGE -> CircleShape
                                PlayerType.CLASSIC -> RoundedCornerShape(6.dp)
                            },
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Res.string.settings_preview_song), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            stringResource(Res.string.settings_preview_artist),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
                SliderStylePreview(settings.sliderStyle, Modifier.fillMaxWidth(), bufferedFraction = 0.85f)
                PlayerPreviewControls()
                MiniPlayerPreview()
            }
        }
    }
}

@Composable
private fun PlayerPreviewControls() {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    val accent = if (settings.monochromePlayerControls) colors.onSurface else colors.primary
    val onAccent = if (settings.monochromePlayerControls) colors.surface else colors.onPrimary
    val side = if (settings.monochromePlayerControls) colors.surfaceContainerHighest else colors.secondaryContainer
    val onSide = if (settings.monochromePlayerControls) colors.onSurface else colors.onSecondaryContainer
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        PreviewIconButton(MegaPlayerIcons.Rounded.SkipPrevious, 40.dp, CircleShape, side, onSide)
        PreviewIconButton(
            MegaPlayerIcons.Filled.PlayArrow,
            52.dp,
            if (settings.useRoundedRectPlayButton) RoundedCornerShape(16.dp) else CircleShape,
            accent,
            onAccent,
        )
        PreviewIconButton(MegaPlayerIcons.Rounded.SkipNext, 40.dp, CircleShape, side, onSide)
    }
}

@Composable
private fun MiniPlayerPreview() {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerHigh),
    ) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PreviewArtwork(34.dp, RoundedCornerShape(8.dp))
            Text(
                stringResource(Res.string.settings_preview_song),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(MegaPlayerIcons.Filled.PlayArrow, null, tint = colors.onSurface, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
internal fun SoundPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    val seconds = if (settings.crossfadeEnabled) settings.crossfadeDuration.roundToInt() else 0
    val overlap by animateFloatAsState((seconds / MAX_PREVIEW_CROSSFADE).coerceIn(0f, 1f), label = "crossfadePreview")
    SettingsPreviewFrame(180.dp, modifier) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row {
                Text(
                    stringResource(Res.string.settings_preview_first_song),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    maxLines = 1,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    stringResource(Res.string.settings_preview_second_song),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.tertiary,
                    maxLines = 1,
                )
            }
            val first = colors.primary
            val second = colors.tertiary
            val levelled = settings.audioNormalization
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val step = size.width / PREVIEW_BARS
                val half = overlap * 0.25f

                fun bars(
                    color: Color,
                    gain: Float,
                    volume: (Float) -> Float,
                ) {
                    repeat(PREVIEW_BARS) { index ->
                        val position = (index + 0.5f) / PREVIEW_BARS
                        val level = PREVIEW_LEVELS[index % PREVIEW_LEVELS.size] * gain * volume(position)
                        if (level <= 0.01f) return@repeat
                        val height = size.height * level
                        drawRoundRect(
                            color = color.copy(alpha = 0.75f),
                            topLeft = Offset(index * step + step * 0.2f, size.height - height),
                            size = Size(step * 0.6f, height),
                            cornerRadius = CornerRadius(step * 0.3f),
                        )
                    }
                }

                fun fade(position: Float): Float =
                    if (half < 0.01f) {
                        if (position < 0.5f) 0f else 1f
                    } else {
                        ((position - 0.5f + half) / (2 * half)).coerceIn(0f, 1f)
                    }
                bars(first, 1f) { 1f - fade(it) }
                bars(second, if (levelled) 1f else 0.6f, ::fade)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(
                        if (levelled) Res.string.settings_preview_volume_levelled else Res.string.settings_preview_volume_original,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(Res.string.settings_preview_seconds, seconds),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
internal fun LibraryPreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    val columns = settings.libraryGridColumns
    val names =
        listOfNotNull(
            Res.string.settings_preview_liked.takeIf { settings.showLikedPlaylist },
            Res.string.settings_preview_downloaded.takeIf { settings.showDownloadedPlaylist },
            Res.string.settings_preview_playlist_road,
            Res.string.settings_preview_playlist_evening,
            Res.string.settings_preview_playlist_sport,
            Res.string.settings_preview_playlist_morning,
            Res.string.settings_preview_playlist_home,
        ).take(columns * 2)
    SettingsPreviewFrame(190.dp, modifier) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            names.chunked(columns).forEach { row ->
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEachIndexed { index, name ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier
                                    .fillMaxWidth(if (settings.gridItemSize == GridItemSize.BIG) 1f else 0.72f)
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (index % 2 == 0) colors.primaryContainer else colors.tertiaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(MegaPlayerIcons.Outlined.MusicNote, null, tint = colors.onSurfaceVariant)
                            }
                            Text(
                                stringResource(name),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
internal fun CachePreview(modifier: Modifier = Modifier) {
    val settings = Settings.shared
    val colors = MaterialTheme.colorScheme
    val formatFileSize = rememberFileSizeFormatter()
    val limits =
        listOf(
            Triple(Res.string.settings_preview_cache_songs, settings.maxSongCacheSize, colors.primary),
            Triple(Res.string.settings_preview_cache_images, settings.maxImageCacheSize, colors.tertiary),
            Triple(Res.string.settings_preview_cache_covers, settings.animatedArtworkCacheSize, colors.onSurfaceVariant),
        )
    // A negative limit means no limit at all, so there is no total to show.
    val unlimited = limits.any { it.second < 0 }
    val total = limits.sumOf { it.second.coerceAtLeast(0).toLong() }
    SettingsPreviewFrame(150.dp, modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(
                if (unlimited) {
                    stringResource(Res.string.settings_preview_cache_unlimited)
                } else {
                    stringResource(Res.string.settings_preview_cache_total, formatFileSize(total * 1024L * 1024L))
                },
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(20.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerHighest),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                val largest = limits.maxOf { it.second }.coerceAtLeast(1)
                limits.filter { it.second != 0 }.forEach { (_, limit, color) ->
                    Box(Modifier.weight((if (limit < 0) largest * 2 else limit).toFloat()).fillMaxHeight().background(color))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                limits.forEach { (label, _, color) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                        Text(
                            stringResource(label),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private const val MAX_PREVIEW_CROSSFADE = 15f
private const val PREVIEW_BARS = 32
private val PREVIEW_LEVELS = listOf(0.45f, 0.7f, 0.95f, 0.6f, 0.85f, 0.5f, 0.75f, 1f, 0.65f, 0.4f)
