package com.megaplayer.android.youtube

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

internal val YouTubeRed = Color(0xFFFF0033)
internal val YouTubeBlue = Color(0xFF3EA6FF)

private val Ink = Color(0xFFF1F1F1)
private val Night = Color(0xFF0F0F0F)
private val Chip = Color(0xFF272727)
private val Muted = Color(0xFFAAAAAA)

/** YouTube's own dark colours, the same in the app's light theme. */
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
