@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.BasicAlertDialog as MaterialBasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.megaplayer.shared.ui.theme.currentAppearanceLocals
import com.megaplayer.shared.ui.utils.toPolygonShape
import com.megaplayer.shared.ui.utils.verticalScrollWithDrag
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Native dialog layers replace density and touch configuration, so restore the app values.

@Composable
fun BasicAlertDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    MaterialBasicAlertDialog(
        onDismissRequest,
        modifier.popupMotion(),
        properties,
    ) {
        CompositionLocalProvider(*appearanceLocals, content = content)
    }
}

/**
 * A question or a small form. It comes from below like the menus do: with an [icon] the text stands in the middle, without one
 * it starts at the edge, as forms do. [destructive] colors the main answer as one that cannot be taken back.
 */
@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    destructive: Boolean = false,
    properties: DialogProperties = DialogProperties(),
) {
    val scope = rememberCoroutineScope()
    val session = rememberUpdatedState(LocalPopupSession.current)
    val sheetState = rememberWholeSheetState()
    ModalBottomSheet(
        onDismissRequest = {
            onDismissRequest()
            // A question that must be answered ignores the request, so a sheet swiped away has to come back.
            scope.launch {
                delay(RETURN_DELAY_MS)
                if (session.value?.state?.targetVisible != false) sheetState.show()
            }
        },
        modifier = modifier,
        sheetState = sheetState,
        gesturesEnabled = properties.dismissOnClickOutside,
        properties =
            ModalBottomSheetProperties(
                shouldDismissOnBackPress = properties.dismissOnBackPress,
                shouldDismissOnClickOutside = properties.dismissOnClickOutside,
            ),
    ) {
        val centered = icon != null
        val colors = MaterialTheme.colorScheme
        BoxWithConstraints {
            // In landscape or above the keyboard the title and the buttons can take all the height, so everything scrolls.
            val available = maxHeight
            val short = available < SHORT_SHEET_HEIGHT
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .then(if (short) Modifier.verticalScrollWithDrag(rememberScrollState()) else Modifier)
                        .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 20.dp),
                horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
            ) {
                icon?.let {
                    val container = if (destructive) colors.errorContainer else colors.secondaryContainer
                    val content = if (destructive) colors.onErrorContainer else colors.onSecondaryContainer
                    Box(
                        Modifier.size(68.dp).background(container, MaterialShapes.Cookie9Sided.toPolygonShape()),
                        contentAlignment = Alignment.Center,
                    ) { CompositionLocalProvider(LocalContentColor provides content, content = it) }
                    Spacer(Modifier.height(16.dp))
                }
                val align = if (centered) TextAlign.Center else TextAlign.Unspecified
                title?.let {
                    val style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, textAlign = align)
                    ProvideTextStyle(style, it)
                }
                text?.let {
                    if (title != null) Spacer(Modifier.height(if (centered) 8.dp else 16.dp))
                    Box(if (short) Modifier.heightIn(max = available) else Modifier.weight(1f, fill = false)) {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(textAlign = align)) {
                            CompositionLocalProvider(LocalContentColor provides colors.onSurfaceVariant, content = it)
                        }
                    }
                }
                DialogButtons(Modifier.padding(top = 20.dp)) {
                    dismissButton?.let { CompositionLocalProvider(LocalDialogAction provides DialogAction.Dismiss, content = it) }
                    val main = if (destructive) DialogAction.Destroy else DialogAction.Confirm
                    CompositionLocalProvider(LocalDialogAction provides main, content = confirmButton)
                }
            }
        }
    }
}

private const val RETURN_DELAY_MS = 150L
private val SHORT_SHEET_HEIGHT = 360.dp
