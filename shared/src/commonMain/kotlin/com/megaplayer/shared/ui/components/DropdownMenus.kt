@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenuPopupPositionProvider
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.window.PopupProperties
import com.megaplayer.shared.settings.PopupAnimation
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.theme.currentAppearanceLocals
import androidx.compose.material3.DropdownMenu as MaterialDropdownMenu
import androidx.compose.material3.DropdownMenuPopup as MaterialDropdownMenuPopup

@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset.Zero,
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = MenuDefaults.DefaultMenuProperties,
    shape: Shape = MenuDefaults.shape,
    containerColor: Color = MenuDefaults.containerColor,
    tonalElevation: Dp = MenuDefaults.TonalElevation,
    shadowElevation: Dp = MenuDefaults.ShadowElevation,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    MenuMotion { menuMotion ->
        MaterialDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            offset = offset,
            scrollState = scrollState,
            properties = properties,
            shape = shape,
            containerColor = containerColor,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            border = border,
        ) {
            CompositionLocalProvider(*appearanceLocals) { menuMotion { content() } }
        }
    }
}

@Composable
fun DropdownMenuPopup(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    popupPositionProvider: DropdownMenuPopupPositionProvider =
        MenuDefaults.rememberDropdownMenuPopupPositionProvider(MenuAnchorPosition.Below),
    properties: PopupProperties = MenuDefaults.DefaultMenuProperties,
    content: @Composable ColumnScope.() -> Unit,
) {
    val appearanceLocals = currentAppearanceLocals()
    MenuMotion { menuMotion ->
        MaterialDropdownMenuPopup(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            popupPositionProvider = popupPositionProvider,
            properties = properties,
        ) {
            CompositionLocalProvider(*appearanceLocals) { menuMotion { content() } }
        }
    }
}

/** Material menus take their motion from the theme, so the theme changes around the menu and changes back for its content. */
@Composable
private fun MenuMotion(menu: @Composable (restore: @Composable (@Composable () -> Unit) -> Unit) -> Unit) {
    val animation = Settings.shared.popupAnimation
    val scheme = MaterialTheme.motionScheme
    if (animation == PopupAnimation.SCALE_FADE) {
        menu { it() }
        return
    }
    val indication = LocalIndication.current
    val menuScheme = remember(scheme, animation) { MenuMotionScheme(scheme, fades = animation == PopupAnimation.FADE) }
    MaterialTheme(motionScheme = menuScheme) {
        menu { content ->
            MaterialTheme(motionScheme = scheme) {
                CompositionLocalProvider(LocalIndication provides indication, content = content)
            }
        }
    }
}

private class MenuMotionScheme(
    private val scheme: MotionScheme,
    private val fades: Boolean,
) : MotionScheme by scheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = snap()

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = snap()

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = snap()

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = if (fades) scheme.defaultEffectsSpec() else snap()

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = if (fades) scheme.fastEffectsSpec() else snap()

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = if (fades) scheme.slowEffectsSpec() else snap()
}
