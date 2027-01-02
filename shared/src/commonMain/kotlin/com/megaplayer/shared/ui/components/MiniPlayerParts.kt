@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.megaplayer.shared.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.action_like
import com.megaplayer.shared.generated.resources.add_to_favorites
import com.megaplayer.shared.generated.resources.add_to_playlist
import com.megaplayer.shared.generated.resources.close
import com.megaplayer.shared.generated.resources.loading
import com.megaplayer.shared.generated.resources.mini_player_play_pause_button
import com.megaplayer.shared.generated.resources.mini_player_subscribe_artist
import com.megaplayer.shared.generated.resources.mini_player_unsubscribe_artist
import com.megaplayer.shared.generated.resources.mini_player_window_button
import com.megaplayer.shared.generated.resources.next
import com.megaplayer.shared.generated.resources.pause
import com.megaplayer.shared.generated.resources.play
import com.megaplayer.shared.generated.resources.previous
import com.megaplayer.shared.generated.resources.remove_from_favorites
import com.megaplayer.shared.generated.resources.subscribe
import com.megaplayer.shared.settings.MiniPlayerBackground
import com.megaplayer.shared.settings.MiniPlayerButton
import com.megaplayer.shared.settings.MiniPlayerLook
import com.megaplayer.shared.settings.MiniPlayerProgress
import com.megaplayer.shared.settings.miniButtonsThatFit
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Between the edge of the card and its picture. */
val MiniPlayerPictureInset = 6.dp

private val PictureToText = 12.dp
private val ButtonsToEdge = 4.dp

/** The corners of the picture run along the ones of the card. */
val MiniPlayerLook.pictureCorner: Dp
    get() = (cornerDp.dp - MiniPlayerPictureInset).coerceAtLeast(minOf(cornerDp, 4).dp)

val MiniPlayerLook.pictureHeight: Dp
    get() = heightDp.dp - MiniPlayerPictureInset * 2

/** A background made of the artwork needs one. */
fun MiniPlayerLook.withArtwork(present: Boolean): MiniPlayerLook =
    if (!present && (background == MiniPlayerBackground.BLURRED_ARTWORK || background == MiniPlayerBackground.GRADIENT)) {
        copy(background = MiniPlayerBackground.DEFAULT)
    } else {
        this
    }

@Immutable
class MiniPlayerColors(
    /** Lies under the backdrop, with the transparency that was asked for. */
    val container: Color,
    val content: Color,
    val secondary: Color,
    val progress: Color,
)

@Composable
fun miniPlayerColors(look: MiniPlayerLook): MiniPlayerColors {
    val scheme = MaterialTheme.colorScheme
    val opacity = look.opacityPercent / 100f
    return when (look.background) {
        MiniPlayerBackground.DEFAULT -> {
            MiniPlayerColors(
                container = scheme.surfaceContainerHigh.copy(alpha = opacity),
                content = scheme.onSurface,
                secondary = scheme.onSurfaceVariant,
                progress = scheme.primary,
            )
        }

        MiniPlayerBackground.SOLID_BLACK -> {
            darkMiniPlayerColors(Color.Black.copy(alpha = opacity))
        }

        // The backdrop brings its own transparency.
        MiniPlayerBackground.BLURRED_ARTWORK, MiniPlayerBackground.GRADIENT -> {
            darkMiniPlayerColors(Color.Black.copy(alpha = if (opacity < 1f) 0f else 1f))
        }
    }
}

private fun darkMiniPlayerColors(container: Color) =
    MiniPlayerColors(container, content = Color.White, secondary = Color.White.copy(alpha = 0.75f), progress = Color.White)

/** What the artwork adds to the background. [blurred] draws the blurred picture. */
@Composable
fun BoxScope.MiniPlayerBackdrop(
    look: MiniPlayerLook,
    gradient: List<Color>,
    blurred: @Composable (Modifier) -> Unit,
) {
    val opacity = look.opacityPercent / 100f
    when (look.background) {
        MiniPlayerBackground.BLURRED_ARTWORK -> {
            Box(Modifier.matchParentSize().graphicsLayer { alpha = opacity }) {
                blurred(Modifier.matchParentSize())
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.45f)))
            }
        }

        MiniPlayerBackground.GRADIENT -> {
            val colors = if (gradient.size > 1) gradient else NeutralGradient
            Box(
                Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = opacity }
                    .background(Brush.horizontalGradient(colors))
                    .background(Color.Black.copy(alpha = 0.25f)),
            )
        }

        MiniPlayerBackground.DEFAULT, MiniPlayerBackground.SOLID_BLACK -> {
            Unit
        }
    }
}

private val NeutralGradient = listOf(Color(0xFF424242), Color(0xFF212121))

/** Lies between the background and the content, so it never covers a button. */
@Composable
fun BoxScope.MiniPlayerProgressBar(
    look: MiniPlayerLook,
    color: Color,
    progress: () -> Float,
) {
    if (look.progress == MiniPlayerProgress.NONE) return
    Box(
        Modifier.matchParentSize().graphicsLayer().drawBehind {
            val part = progress().coerceIn(0f, 1f)
            val fromRight = layoutDirection == LayoutDirection.Rtl
            if (look.progress == MiniPlayerProgress.BACKGROUND) {
                val width = size.width * part
                drawRect(color, Offset(if (fromRight) size.width - width else 0f, 0f), Size(width, size.height), alpha = 0.2f)
                return@drawBehind
            }
            // Between the round corners, where the whole line can be seen.
            val inset = look.cornerDp.dp.toPx()
            val line = Size(size.width - inset * 2, 3.dp.toPx())
            val top = if (look.progress == MiniPlayerProgress.TOP) 0f else size.height - line.height
            val round = CornerRadius(if (inset > 0f) line.height / 2 else 0f)
            val width = line.width * part
            drawRoundRect(color, Offset(inset, top), line, round, alpha = 0.2f)
            drawRoundRect(color, Offset(if (fromRight) size.width - inset - width else inset, top), Size(width, line.height), round)
        },
    )
}

@Immutable
data class MiniPlayerButtonState(
    val playing: Boolean,
    val loading: Boolean = false,
    val liked: Boolean = false,
    val subscribed: Boolean = false,
    val canGoBack: Boolean = true,
    val canGoOn: Boolean = true,
)

/** The picture, the texts and the buttons of a mini player. */
@Composable
fun MiniPlayerRow(
    look: MiniPlayerLook,
    colors: MiniPlayerColors,
    title: String,
    subtitle: String,
    state: MiniPlayerButtonState,
    onButton: (MiniPlayerButton) -> Unit,
    pictureWidth: Dp,
    modifier: Modifier = Modifier,
    textModifier: Modifier = Modifier,
    badge: (@Composable () -> Unit)? = null,
    picture: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val textAndButtons = maxWidth - MiniPlayerPictureInset - pictureWidth - PictureToText - ButtonsToEdge
        val buttons = miniButtonsThatFit(look.buttons, textAndButtons.value)
        val titleStyle = MaterialTheme.typography.bodyMedium
        val subtitleStyle = MaterialTheme.typography.bodySmall
        // The largest fonts leave room for the title only.
        val twoLines =
            with(LocalDensity.current) { lineHeight(titleStyle) + lineHeight(subtitleStyle) <= (look.heightDp.dp - 8.dp).toPx() }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxSize().padding(start = MiniPlayerPictureInset, end = ButtonsToEdge),
        ) {
            Box(Modifier.size(pictureWidth, look.pictureHeight), contentAlignment = Alignment.Center) { picture() }
            Column(Modifier.weight(1f).padding(start = PictureToText), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    badge?.invoke()
                    Text(
                        title,
                        color = colors.content,
                        style = titleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = textModifier,
                    )
                }
                if (twoLines && subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        color = colors.secondary,
                        style = subtitleStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = textModifier,
                    )
                }
            }
            buttons.forEach { MiniPlayerIconButton(it, state, look, colors, onClick = { onButton(it) }) }
        }
    }
}

private fun Density.lineHeight(style: TextStyle): Float =
    if (style.lineHeight.isSpecified && style.lineHeight.isSp) style.lineHeight.toPx() else style.fontSize.toPx() * 1.4f

@Composable
private fun MiniPlayerIconButton(
    button: MiniPlayerButton,
    state: MiniPlayerButtonState,
    look: MiniPlayerLook,
    colors: MiniPlayerColors,
    onClick: () -> Unit,
) {
    val enabled =
        when (button) {
            MiniPlayerButton.PREVIOUS -> state.canGoBack
            MiniPlayerButton.NEXT -> state.canGoOn
            else -> true
        }
    val label =
        stringResource(
            when (button) {
                MiniPlayerButton.PLAY -> if (state.playing) Res.string.pause else Res.string.play
                MiniPlayerButton.LIKE -> if (state.liked) Res.string.remove_from_favorites else Res.string.add_to_favorites
                MiniPlayerButton.SUBSCRIBE -> if (state.subscribed) SubscribedLabel else NotSubscribedLabel
                else -> button.label
            },
        )
    val icon =
        when (button) {
            MiniPlayerButton.PLAY -> if (state.playing) MegaPlayerIcons.Rounded.Pause else MegaPlayerIcons.Rounded.PlayArrow
            MiniPlayerButton.LIKE -> if (state.liked) MegaPlayerIcons.Filled.Favorite else MegaPlayerIcons.Outlined.FavoriteBorder
            MiniPlayerButton.SUBSCRIBE -> if (state.subscribed) MegaPlayerIcons.Filled.PersonRemove else MegaPlayerIcons.Filled.PersonAdd
            else -> button.icon
        }
    val marked = (button == MiniPlayerButton.LIKE && state.liked) || (button == MiniPlayerButton.SUBSCRIBE && state.subscribed)
    val tint =
        when {
            !enabled -> colors.content.copy(alpha = 0.38f)
            marked && !look.background.isDark -> MaterialTheme.colorScheme.primary
            else -> colors.content
        }
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(),
        enabled = enabled,
        modifier = Modifier.testTag("mini_player_${button.name.lowercase()}").focusOutline(CircleShape),
    ) {
        if (button == MiniPlayerButton.PLAY && state.loading) {
            val loading = stringResource(Res.string.loading)
            LoadingIndicator(Modifier.size(32.dp).semantics { contentDescription = loading }, color = colors.content)
        } else {
            Icon(icon, label, tint = tint, modifier = Modifier.size(if (button == MiniPlayerButton.PLAY) 28.dp else 24.dp))
        }
    }
}

private val SubscribedLabel = Res.string.mini_player_unsubscribe_artist
private val NotSubscribedLabel = Res.string.mini_player_subscribe_artist

/** The name in the settings, where nothing plays. */
internal val MiniPlayerButton.label: StringResource
    get() =
        when (this) {
            MiniPlayerButton.PLAY -> Res.string.mini_player_play_pause_button
            MiniPlayerButton.CLOSE -> Res.string.close
            MiniPlayerButton.NEXT -> Res.string.next
            MiniPlayerButton.PREVIOUS -> Res.string.previous
            MiniPlayerButton.LIKE -> Res.string.action_like
            MiniPlayerButton.WINDOW -> Res.string.mini_player_window_button
            MiniPlayerButton.PLAYLIST -> Res.string.add_to_playlist
            MiniPlayerButton.SUBSCRIBE -> Res.string.subscribe
        }

internal val MiniPlayerButton.icon: ImageVector
    get() =
        when (this) {
            MiniPlayerButton.PLAY -> MegaPlayerIcons.Rounded.PlayArrow
            MiniPlayerButton.CLOSE -> MegaPlayerIcons.Outlined.Close
            MiniPlayerButton.NEXT -> MegaPlayerIcons.Rounded.SkipNext
            MiniPlayerButton.PREVIOUS -> MegaPlayerIcons.Rounded.SkipPrevious
            MiniPlayerButton.LIKE -> MegaPlayerIcons.Outlined.FavoriteBorder
            MiniPlayerButton.WINDOW -> MegaPlayerIcons.Outlined.PictureInPicture
            MiniPlayerButton.PLAYLIST -> MegaPlayerIcons.AutoMirrored.Outlined.PlaylistAdd
            MiniPlayerButton.SUBSCRIBE -> MegaPlayerIcons.Filled.PersonAdd
        }
