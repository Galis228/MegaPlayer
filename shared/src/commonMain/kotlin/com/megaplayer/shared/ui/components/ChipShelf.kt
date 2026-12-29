package com.megaplayer.shared.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.chip_content_description
import com.megaplayer.shared.ui.theme.LocalYouTubeLook
import com.megaplayer.shared.ui.tv.tvFocusHighlight
import com.megaplayer.shared.ui.utils.carouselScroll
import org.jetbrains.compose.resources.stringResource

private val ChipShelfHeight = 48.dp
private val YouTubeChipShape = RoundedCornerShape(9.dp)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ChipShelf(
    options: List<T>,
    selectedOption: T?,
    onSelectionChange: (T?) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    allLabel: String? = null,
    pinnedLabel: String? = null,
    onPinnedClick: () -> Unit = {},
    selectionRequired: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = if (LocalYouTubeLook.current) 12.dp else 18.dp),
    leadingContent: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = ChipShelfHeight)
                .clipToBounds()
                .selectableGroup()
                .carouselScroll(scrollState)
                .horizontalScroll(scrollState)
                .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingContent?.invoke()
        pinnedLabel?.let { text ->
            ShelfChip(
                text = text,
                selected = true,
                onClick = onPinnedClick,
            )
        }
        allLabel?.let { text ->
            ShelfChip(
                text = text,
                selected = selectedOption == null,
                onClick = { onSelectionChange(null) },
            )
        }
        options.forEach { option ->
            val selected = selectedOption == option
            ShelfChip(
                text = label(option),
                selected = selected,
                onClick = {
                    onSelectionChange(
                        if (selected && !selectionRequired) null else option,
                    )
                },
            )
        }
        trailingContent?.invoke()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShelfChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val chipDescription = stringResource(Res.string.chip_content_description, text)
    ExpressiveFilterChip(
        selected = selected,
        onClick = onClick,
        modifier =
            Modifier.clearAndSetSemantics {
                contentDescription = chipDescription
                role = Role.Button
                this.selected = selected
                onClick {
                    onClick()
                    true
                }
            },
        label = {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        },
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (LocalYouTubeLook.current) {
        val colors = MaterialTheme.colorScheme
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                modifier
                    .heightIn(min = ChipShelfHeight)
                    .pressEffect(enabled)
                    .tvFocusHighlight(YouTubeChipShape)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = Role.Button,
                        interactionSource = null,
                        indication = null,
                        onClick = onClick,
                    ),
        ) {
            Box(
                Modifier
                    .background(if (selected) colors.primary else colors.surfaceContainerHigh, YouTubeChipShape)
                    .padding(horizontal = 13.dp, vertical = 8.dp),
            ) {
                CompositionLocalProvider(LocalContentColor provides if (selected) colors.onPrimary else colors.onSurface, content = label)
            }
        }
        return
    }
    val labelLineHeight = MaterialTheme.typography.labelLarge.lineHeight
    val chipHeight =
        with(LocalDensity.current) {
            val contentPadding = ButtonDefaults.ExtraSmallContentPadding
            maxOf(
                ButtonDefaults.ExtraSmallContainerHeight,
                labelLineHeight.toDp() + contentPadding.calculateTopPadding() + contentPadding.calculateBottomPadding(),
            )
        }
    ToggleButton(
        checked = selected,
        onCheckedChange = { onClick() },
        enabled = enabled,
        shapes = ToggleButtonDefaults.shapesFor(chipHeight),
        colors =
            ToggleButtonDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface,
                checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
        contentPadding = ButtonDefaults.ExtraSmallContentPadding,
        modifier =
            modifier
                .heightIn(min = chipHeight)
                .pressEffect(enabled)
                .tvFocusHighlight(ToggleButtonDefaults.shape)
                .semantics { this.selected = selected },
    ) {
        label()
    }
}
