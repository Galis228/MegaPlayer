package com.megaplayer.android.youtube

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.megaplayer.shared.ui.components.RecoloredTheme
import com.megaplayer.shared.ui.theme.LocalPlayerDarkThemeColorScheme

internal val YouTubeRed = Color(0xFFFF0033)
private val YouTubeBlue = Color(0xFF3EA6FF)
private val YouTubeDarkBlue = Color(0xFF065FD4)

/** Links and marks of something new: YouTube's blue, or its place in the colours of the wallpaper. */
internal val linkColor: Color
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.colorScheme.tertiary

/** Links inside a text, such as the times in comments: always blue, whatever the wallpaper is. */
internal val textLinkColor: Color
    @Composable @ReadOnlyComposable
    get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) YouTubeBlue else YouTubeDarkBlue

private val Ink = Color(0xFFF1F1F1)
private val Night = Color(0xFF0F0F0F)
private val Chip = Color(0xFF272727)
private val Muted = Color(0xFFAAAAAA)

/** YouTube's own dark colours, for the app without Material You. */
internal val YouTubeColorScheme =
    darkColorScheme(
        primary = Ink,
        onPrimary = Night,
        primaryContainer = Color(0xFF3A3A3A),
        onPrimaryContainer = Ink,
        secondary = Ink,
        onSecondary = Night,
        secondaryContainer = Color(0xFF3A3A3A),
        onSecondaryContainer = Ink,
        tertiary = YouTubeBlue,
        onTertiary = Night,
        tertiaryContainer = Color(0xFF263850),
        onTertiaryContainer = Ink,
        background = Night,
        onBackground = Ink,
        surface = Night,
        onSurface = Ink,
        surfaceVariant = Chip,
        onSurfaceVariant = Muted,
        surfaceTint = Night,
        surfaceBright = Color(0xFF3A3A3A),
        surfaceDim = Night,
        surfaceContainerLowest = Color(0xFF0A0A0A),
        surfaceContainerLow = Color(0xFF212121),
        surfaceContainer = Color(0xFF1C1C1C),
        surfaceContainerHigh = Chip,
        surfaceContainerHighest = Color(0xFF333333),
        outline = Color(0xFF717171),
        outlineVariant = Color(0xFF3A3A3A),
    )

/** Dark in every theme, because it lies on a video. */
@Composable
internal fun OverVideoTheme(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val app = MaterialTheme.colorScheme
    val scheme = if (!enabled || app.surface.luminance() < 0.5f) app else LocalPlayerDarkThemeColorScheme.current ?: YouTubeColorScheme
    RecoloredTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
    }
}
