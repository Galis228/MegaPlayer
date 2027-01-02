package com.megaplayer.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.megaplayer.shared.ui.navigation.blockInput
import com.megaplayer.shared.ui.navigation.rememberNavigationMotion

/**
 * The pages of one sheet, which change places the way the pages of the app do. [isFirst] tells the page that the others were
 * opened from, so that going back to it moves the other way.
 */
@Composable
fun <T> SheetPages(
    page: T,
    isFirst: (T) -> Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val motion = rememberNavigationMotion()
    AnimatedContent(
        targetState = page,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = { motion.transition(isPop = isFirst(targetState)) },
        label = "sheetPage",
    ) { shown ->
        Box(Modifier.fillMaxWidth().blockInput(transition.targetState != EnterExitState.Visible)) { content(shown) }
    }
}
