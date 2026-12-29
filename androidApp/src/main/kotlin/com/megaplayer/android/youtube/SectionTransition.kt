package com.megaplayer.android.youtube

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.LocalListAppearance
import com.megaplayer.shared.ui.components.rememberListAppearance
import com.megaplayer.shared.ui.navigation.rememberNavigationMotion

/** True while the page of a section moves away. It has to let go of the player, the back gesture and the status bar at once. */
val LocalSectionLeaving = compositionLocalOf { false }

/** The page of the open [section]. The page of the previous one stays only until the two have changed places. */
@Composable
fun SectionTransition(
    section: AppSection,
    content: @Composable (AppSection) -> Unit,
) {
    val motion = rememberNavigationMotion()
    // Kept here because the page of a section goes away with it.
    val appearances = AppSection.entries.map { rememberListAppearance(it) }
    AnimatedContent(
        targetState = section,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            motion.switchTransition(Settings.shared.sectionTransition, targetState.ordinal - initialState.ordinal) using null
        },
        label = "section",
    ) { shown ->
        val moving = transition.currentState != transition.targetState
        Box(
            Modifier
                .fillMaxSize()
                .then(if (moving) Modifier.background(MaterialTheme.colorScheme.surface) else Modifier),
        ) {
            CompositionLocalProvider(
                LocalSectionLeaving provides (transition.targetState == EnterExitState.PostExit),
                LocalListAppearance provides appearances[shown.ordinal],
            ) {
                content(shown)
            }
        }
    }
}
