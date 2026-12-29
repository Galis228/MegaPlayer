package com.megaplayer.shared.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.ui.tv.tvFocusHighlight

/** The row under the preview that switches the groups of a long page. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsPageTabRow(
    tabs: SettingsPageTabs,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    Row(
        modifier.horizontalScroll(rememberScrollState()).selectableGroup().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.choices.forEach { tab ->
            val selected = tabs.selected == tab.id
            val container by animateColorAsState(
                if (selected) colors.primary else colors.surfaceContainerHigh,
                motion.defaultEffectsSpec(),
                label = "tabContainer",
            )
            val content by animateColorAsState(
                if (selected) colors.onPrimary else colors.onSurface,
                motion.defaultEffectsSpec(),
                label = "tabContent",
            )
            val corner by animateDpAsState(if (selected) 24.dp else 12.dp, motion.fastSpatialSpec(), label = "tabCorner")
            val shape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
            val place = remember { BringIntoViewRequester() }
            LaunchedEffect(selected) { if (selected) place.bringIntoView() }
            Box(
                Modifier
                    .bringIntoViewRequester(place)
                    .tvFocusHighlight(shape)
                    .heightIn(min = 48.dp)
                    .clip(shape)
                    .background(container)
                    .selectable(selected = selected, role = Role.Tab) { tabs.selected = tab.id }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(tab.label, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            }
        }
    }
}
