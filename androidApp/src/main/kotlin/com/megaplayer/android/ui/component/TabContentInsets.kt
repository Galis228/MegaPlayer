package com.megaplayer.android.ui.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.exclude
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.ui.utils.derivedInset

val TabTopBarHeight = 64.dp

/** Whether music has the header of all sections too; a television and a desktop window keep a bar of their own. */
val LocalUsesAppHeader = staticCompositionLocalOf { false }

/** The height of the bar above the tabs. */
val LocalTabTopBarHeight = staticCompositionLocalOf { TabTopBarHeight }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun tabContentTopPadding(): Dp {
    val insets = TopAppBarDefaults.windowInsets.exclude(WindowInsets.captionBar)
    return derivedInset(insets) { insets.getTop(this).toDp() } + LocalTabTopBarHeight.current
}
