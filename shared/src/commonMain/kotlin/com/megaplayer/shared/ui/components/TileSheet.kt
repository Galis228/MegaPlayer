@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.utils.toPolygonShape
import com.megaplayer.shared.ui.utils.verticalScrollWithDrag

/** The menus of the player: a large colored header and buttons that are easy to hit without looking. */
@Composable
fun TileSheet(
    onDismissRequest: () -> Unit,
    title: String,
    icon: ImageVector,
    supportingText: String? = null,
    sheetState: ModalSheetState = rememberWholeSheetState(),
    /** Leads to the menu this one was opened from; null for a menu of the first level. */
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val back = rememberSheetBack(sheetState, onBack)
    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState, dragHandle = null) {
        TileSheetContent(title, supportingText = supportingText, leading = { TileHeaderIcon(icon) }, onBack = back, content = content)
    }
}

/** The header stays while [content] scrolls under it. */
@Composable
fun TileSheetContent(
    title: String,
    supportingText: String? = null,
    supportingLinks: AnnotatedString? = null,
    leading: (@Composable () -> Unit)? = null,
    /** Leads to the previous page, by the arrow and by the system Back. */
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        TileHeader(title, supportingText, supportingLinks, leading, onBack)
        Column(
            modifier =
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScrollWithDrag(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}

@Composable
private fun TileHeader(
    title: String,
    supportingText: String?,
    supportingLinks: AnnotatedString?,
    leading: (@Composable () -> Unit)?,
    onBack: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(LocalContentColor.current.copy(alpha = 0.4f), CircleShape),
            )
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = if (onBack == null) 18.dp else 8.dp, end = 20.dp, top = 10.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (onBack == null) 16.dp else 12.dp),
            ) {
                onBack?.let { SheetBackButton(it) }
                if (showsLeading(onBack)) leading?.invoke()
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    val support = supportingLinks ?: supportingText?.takeIf(String::isNotBlank)?.let(::AnnotatedString)
                    support?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalContentColor.current.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TileHeaderIcon(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.size(72.dp).background(colors.primary, MaterialShapes.Cookie9Sided.toPolygonShape()),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(28.dp), tint = colors.onPrimary)
    }
}

/** The actions two in a row; the odd last one takes the whole width. A tile that is on is colored, so it needs no switch. */
@Composable
fun TileGrid(
    actions: List<PlayerMenuAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action -> Tile(action, wide = row.size == 1, Modifier.weight(1f).fillMaxHeight()) }
            }
        }
    }
}

/** The most used actions as low pills, two in a row. */
@Composable
fun TilePills(
    actions: List<PlayerMenuAction>,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        actions.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { action ->
                    val on = action.selected == true
                    Surface(
                        shape = CircleShape,
                        color = if (on) colors.primary else colors.secondaryContainer,
                        contentColor = if (on) colors.onPrimary else colors.onSecondaryContainer,
                        modifier =
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 60.dp)
                                .alpha(if (action.enabled) 1f else 0.5f)
                                .playerMenuActionClickable(action, CircleShape),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PlayerMenuActionIcon(action, Modifier.size(24.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                action.title,
                                style = tileTitleStyle(),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Long words break between syllables when a large font leaves too little room for them. */
@Composable
private fun tileTitleStyle(): TextStyle = MaterialTheme.typography.titleSmall.hyphenated()

internal fun TextStyle.hyphenated(): TextStyle = copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph)

@Composable
private fun Tile(
    action: PlayerMenuAction,
    wide: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val on = action.selected == true
    val container by animateColorAsState(
        if (on) colors.tertiaryContainer else colors.surfaceContainerHigh,
        MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val shape = RoundedCornerShape(26.dp)
    Surface(
        shape = shape,
        color = container,
        contentColor =
            when {
                action.destructive -> colors.error
                on -> colors.onTertiaryContainer
                else -> colors.onSurface
            },
        modifier =
            modifier
                .alpha(if (action.enabled) 1f else 0.5f)
                .playerMenuActionClickable(action, shape)
                .then(
                    action.selected?.let {
                        Modifier.semantics {
                            role = Role.Switch
                            toggleableState = ToggleableState(it)
                        }
                    } ?: Modifier,
                ),
    ) {
        if (wide) {
            Row(
                Modifier.heightIn(min = 60.dp).padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerMenuActionIcon(action, Modifier.size(24.dp))
                Spacer(Modifier.width(14.dp))
                TileText(action, Modifier.weight(1f))
                PlayerMenuActionEnd(action)
            }
        } else {
            Column(
                modifier = Modifier.heightIn(min = 92.dp).padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PlayerMenuActionIcon(action, Modifier.size(24.dp))
                    action.value?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(start = 8.dp),
                        )
                    } ?: Spacer(Modifier.weight(1f))
                    if (action.opensMenu) {
                        Icon(MegaPlayerIcons.Outlined.ChevronRight, contentDescription = null, modifier = Modifier.size(22.dp))
                    }
                }
                TileText(action, Modifier.padding(top = 10.dp))
            }
        }
    }
}

@Composable
private fun TileText(
    action: PlayerMenuAction,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(action.title, style = tileTitleStyle(), maxLines = 2, overflow = TextOverflow.Ellipsis)
        action.description?.takeIf(String::isNotBlank)?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = LocalContentColor.current.copy(alpha = 0.75f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
