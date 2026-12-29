package com.megaplayer.shared.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** On Android the music pages share the chips, titles and rows of the YouTube part. Other platforms keep the expressive ones. */
val LocalYouTubeLook = staticCompositionLocalOf { false }

/** The space between the edge of the screen and the shelves of a music page. */
@Composable
@ReadOnlyComposable
fun shelfEdgePadding(isWide: Boolean = false): Dp =
    when {
        isWide -> 24.dp
        LocalYouTubeLook.current -> 12.dp
        else -> 16.dp
    }

/** Song rows bring 8dp of their own padding; this puts their covers in line with the titles above them. */
@Composable
@ReadOnlyComposable
fun songRowEdgePadding(isWide: Boolean = false): Dp = shelfEdgePadding(isWide) - if (LocalYouTubeLook.current) 8.dp else 0.dp
