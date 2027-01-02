@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.back
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import com.megaplayer.shared.ui.navigation.NavigationBackHandler
import com.megaplayer.shared.ui.utils.verticalScrollWithDrag
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

private val GroupPadding = 16.dp
private val GroupGap = 12.dp

/** A sheet that opens whole: menus and questions have no half-open state. */
@Composable
fun rememberWholeSheetState(confirmValueChange: (SheetValue) -> Boolean = { true }): ModalSheetState =
    rememberModalSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded), confirmValueChange)

/**
 * A menu of the app: a title with an icon and blocks of rows below it. Every block brings its own background, so [content]
 * is a list of [PlayerMenuActionGroup], [SheetChoices], [SheetSlider], [SheetChips] and [SheetButtons].
 */
@Composable
fun GroupSheet(
    onDismissRequest: () -> Unit,
    title: String?,
    icon: ImageVector? = null,
    supportingText: String? = null,
    leading: (@Composable () -> Unit)? = icon?.let { { SheetIcon(it) } },
    sheetState: ModalSheetState = rememberWholeSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    /** Leads to the menu this one was opened from; null for a menu of the first level. */
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val back = rememberSheetBack(sheetState, onBack)
    ModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState, sheetMaxWidth = sheetMaxWidth) {
        GroupSheetContent(title, supportingText = supportingText, leading = leading, onBack = back, content = content)
    }
}

/** The inside of a [GroupSheet], for sheets with several pages. */
@Composable
fun GroupSheetContent(
    title: String?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    supportingText: String? = null,
    leading: (@Composable () -> Unit)? = icon?.let { { SheetIcon(it) } },
    /** False when [content] has a list that scrolls itself. */
    scrolls: Boolean = true,
    /** Leads to the previous page, by the arrow and by the system Back. */
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (scrolls) Modifier.verticalScrollWithDrag(rememberScrollState()) else Modifier)
                .padding(start = GroupPadding, end = GroupPadding, bottom = GroupPadding),
        verticalArrangement = Arrangement.spacedBy(GroupGap),
    ) {
        title?.let { SheetTitle(it, supportingText = supportingText, leading = leading, onBack = onBack) }
        content()
    }
}

@Composable
fun SheetTitle(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onBack: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (onBack == null) 16.dp else 12.dp),
    ) {
        onBack?.let { SheetBackButton(it) }
        if (showsLeading(onBack)) leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            if (!supportingText.isNullOrBlank()) {
                Text(
                    supportingText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** With large letters the arrow leaves no room for a picture next to the title. */
@Composable
internal fun showsLeading(onBack: (() -> Unit)?): Boolean = onBack == null || LocalDensity.current.fontScale <= MAX_SCALE_WITH_LEADING

private const val MAX_SCALE_WITH_LEADING = 1.3f

/** The arrow of a submenu. The system Back leads to the same place while [handlesBack]. */
@Composable
fun SheetBackButton(
    onBack: () -> Unit,
    handlesBack: Boolean = true,
) {
    NavigationBackHandler(enabled = handlesBack, onBack = onBack)
    IconButton(onClick = onBack, modifier = Modifier.size(48.dp), shapes = IconButtonDefaults.shapes()) {
        Icon(MegaPlayerIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
    }
}

/** [onBack] after the sheet has slid away, for a submenu in a sheet of its own. */
@Composable
fun rememberSheetBack(
    sheetState: ModalSheetState,
    onBack: (() -> Unit)?,
): (() -> Unit)? {
    val scope = rememberCoroutineScope()
    val back = rememberUpdatedState(onBack)
    if (onBack == null) return null
    return { scope.launch { if (sheetState.hide()) back.value?.invoke() } }
}

@Composable
fun SheetIcon(icon: ImageVector) {
    Box(
        modifier = Modifier.size(52.dp).background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

/** The shape of a row in a block: only the outer corners of the block are round. */
fun groupRowShape(
    index: Int,
    count: Int,
): RoundedCornerShape {
    val top = if (index == 0) 28.dp else 6.dp
    val bottom = if (index == count - 1) 28.dp else 6.dp
    return RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
}

class SheetChoice<T>(
    val value: T,
    val title: String,
    val description: String? = null,
    val enabled: Boolean = true,
    val leading: (@Composable () -> Unit)? = null,
)

/** One of several: the chosen row is colored and round. */
@Composable
fun <T> SheetChoices(
    options: List<SheetChoice<T>>,
    selected: T?,
    modifier: Modifier = Modifier,
    onSelect: (T) -> Unit,
) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, option ->
            val chosen = option.value == selected
            SheetChoiceRow(
                option = option,
                chosen = chosen,
                index = index,
                count = options.size,
                modifier = Modifier.selectable(chosen, enabled = option.enabled, role = Role.RadioButton) { onSelect(option.value) },
            ) { RadioButton(selected = chosen, onClick = null, enabled = option.enabled) }
        }
    }
}

/** Any number of several. */
@Composable
fun <T> SheetChecks(
    options: List<SheetChoice<T>>,
    checked: Set<T>,
    modifier: Modifier = Modifier,
    onToggle: (T, Boolean) -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { index, option ->
            val chosen = option.value in checked
            SheetChoiceRow(
                option = option,
                chosen = chosen,
                index = index,
                count = options.size,
                modifier = Modifier.toggleable(chosen, enabled = option.enabled, role = Role.Checkbox) { onToggle(option.value, it) },
            ) { Checkbox(checked = chosen, onCheckedChange = null, enabled = option.enabled) }
        }
    }
}

/** A row of [SheetChoices] on its own, for long lists that are not composed at once. [modifier] makes it react to a press. */
@Composable
fun SheetChoiceRow(
    option: SheetChoice<*>,
    chosen: Boolean,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    mark: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (chosen) colors.primaryContainer else colors.surfaceContainerHigh,
        MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val shape = if (chosen) RoundedCornerShape(28.dp) else groupRowShape(index, count)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .alpha(if (option.enabled) 1f else 0.5f)
                .focusOutline(shape)
                .clip(shape)
                .background(container)
                .then(modifier)
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        option.leading?.let {
            it()
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                option.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (chosen) colors.onPrimaryContainer else colors.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            option.description?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (chosen) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        mark()
    }
}

/** A block with anything in it. */
@Composable
fun SheetCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), content = content)
    }
}

@Composable
fun SheetSlider(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    onValueChange: (Float) -> Unit,
) {
    SheetCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                Icon(it, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
            }
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            Text(
                valueText,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val state = rememberSliderState(value = value.coerceIn(range), trackRange = range, steps = steps)
        state.value = value.coerceIn(range)
        Slider(
            state = state,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = title },
            colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
        )
    }
}

/** Short answers side by side. The chosen one is filled and round. */
@Composable
fun <T> SheetChips(
    options: List<Pair<T, String>>,
    selected: T?,
    modifier: Modifier = Modifier,
    title: String? = null,
    onSelect: (T) -> Unit,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        title?.let { SheetLabel(it) }
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { (value, label) ->
                val chosen = value == selected
                val colors = MaterialTheme.colorScheme
                val shape = if (chosen) CircleShape else RoundedCornerShape(14.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .focusOutline(shape)
                            .clip(shape)
                            .background(if (chosen) colors.primary else colors.surfaceContainerHighest)
                            .selectable(chosen, role = Role.RadioButton) { onSelect(value) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 18.dp),
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (chosen) colors.onPrimary else colors.onSurface,
                    )
                }
            }
        }
    }
}

/** The name of the block below it. */
@Composable
fun SheetLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 8.dp, top = 4.dp),
    )
}

/** The answers of a sheet: a quiet one on the left and the main one on the right. */
@Composable
fun SheetButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    confirmIcon: ImageVector? = null,
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    dismissText: String? = null,
    dismissEnabled: Boolean = true,
    onDismiss: () -> Unit = {},
) {
    DialogButtons(modifier.padding(top = 4.dp)) {
        dismissText?.let { text ->
            DialogPill(DialogAction.Dismiss, onDismiss, enabled = dismissEnabled) { Text(text) }
        }
        DialogPill(if (destructive) DialogAction.Destroy else DialogAction.Confirm, onConfirm, enabled = confirmEnabled) {
            confirmIcon?.let {
                Icon(it, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
            }
            Text(confirmText)
        }
    }
}

/** A menu that is only a list of actions, in place of a drop-down one. */
@Composable
fun MenuSheet(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    groups: List<List<PlayerMenuAction>>,
    icon: ImageVector? = null,
    supportingText: String? = null,
    onBack: (() -> Unit)? = null,
) {
    PopupVisibility(expanded) {
        GroupSheet(onDismissRequest, title, icon = icon, supportingText = supportingText, onBack = onBack) {
            groups.forEach { group ->
                PlayerMenuActionGroup(
                    group.map { action ->
                        action.copy(onClick = {
                            onDismissRequest()
                            action.onClick()
                        })
                    },
                )
            }
        }
    }
}

/** A choice of one, in place of a drop-down list. */
@Composable
fun <T> ChoiceSheet(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    options: List<SheetChoice<T>>,
    selected: T?,
    icon: ImageVector? = null,
    supportingText: String? = null,
    onBack: (() -> Unit)? = null,
    onSelect: (T) -> Unit,
) {
    PopupVisibility(expanded) {
        GroupSheet(onDismissRequest, title, icon = icon, supportingText = supportingText, onBack = onBack) {
            SheetChoices(options, selected) {
                onDismissRequest()
                onSelect(it)
            }
        }
    }
}
