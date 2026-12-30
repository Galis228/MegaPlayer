package com.megaplayer.android.ui.component

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.megaplayer.android.youtube.AppSection
import com.megaplayer.android.youtube.SectionSwitch
import com.megaplayer.android.youtube.YouTubeAccount
import com.megaplayer.android.youtube.YouTubeRed
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.recognize_nearby_music
import com.megaplayer.shared.generated.resources.search
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.ui.components.HomeTitle
import com.megaplayer.shared.ui.components.IconButton
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val BrandHeight = 56.dp
private val SwitchHeight = 60.dp

/** How much space the header takes below the status bar. In a low window the name and the switch share one line. */
fun appHeaderHeight(lowWindow: Boolean): Dp = if (lowWindow) SwitchHeight else BrandHeight + SwitchHeight

/** Hides the line with the name while a page scrolls down; the switch below it always stays. */
@Stable
class AppHeaderState {
    var hidden by mutableFloatStateOf(0f)
        private set
    var limit = 0f

    /** Shorts have nothing that scrolls under the header, so it stays whole there. */
    var canHide = false

    /** Set by Shorts while one plays: the whole header leaves the picture. */
    var awayFromVideo by mutableStateOf(false)
    private var scrolled = 0f

    /** The latest movement by itself; an earlier one gives way to it and to a finger. */
    private var move = 0

    val connection =
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!canHide) return Offset.Zero
                move++
                scrolled = if (available.y > 0f) 0f else (scrolled - consumed.y).coerceAtLeast(0f)
                hidden = (hidden - consumed.y - available.y.coerceAtLeast(0f)).coerceIn(0f, limit)
                return Offset.Zero
            }

            override suspend fun onPostFling(
                consumed: Velocity,
                available: Velocity,
            ): Velocity {
                // Near the start of a page a hidden name would leave a hole above the first entry.
                if (canHide && hidden > 0f && hidden < limit) moveTo(if (hidden > limit / 2 && scrolled >= limit) limit else 0f)
                return Velocity.Zero
            }
        }

    suspend fun show() {
        scrolled = 0f
        if (hidden != 0f) moveTo(0f)
    }

    private suspend fun moveTo(target: Float) {
        val mine = ++move
        animate(hidden, target) { value, _ -> if (mine == move) hidden = value }
    }
}

/** Null where a page has no header of the app above it. */
val LocalAppHeaderState = staticCompositionLocalOf<AppHeaderState?> { null }

/** A short text that takes the place of the app's name. */
class AppHeaderStatus(
    val text: String,
    val isWarning: Boolean = false,
    val onClick: (() -> Unit)? = null,
)

/** The header of all sections: the name with the bell and the search, and the switch between the sections below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppHeader(
    section: AppSection,
    state: AppHeaderState,
    lowWindow: Boolean,
    onSection: (AppSection) -> Unit,
    onNotifications: () -> Unit,
    onSearch: () -> Unit,
    /** Recognizes the music playing nearby after a long press on the search; null when it is switched off. */
    onRecognize: (() -> Unit)?,
    modifier: Modifier = Modifier,
    status: AppHeaderStatus? = null,
) {
    val colors = MaterialTheme.colorScheme
    val overVideo = section == AppSection.Shorts
    val limit = with(LocalDensity.current) { BrandHeight.toPx() }
    val canHide = !overVideo && !lowWindow && Settings.shared.hideHeaderOnScroll
    LaunchedEffect(state, limit, canHide) {
        state.limit = limit
        state.canHide = canHide
        if (!canHide) state.show()
    }
    val background =
        remember(overVideo, colors.surface) {
            if (overVideo) {
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.8f),
                    0.6f to Color.Black.copy(alpha = 0.45f),
                    1f to Color.Transparent,
                )
            } else {
                SolidColor(colors.surface)
            }
        }
    val away by animateFloatAsState(
        if (overVideo && state.awayFromVideo) 1f else 0f,
        // Another section starts with its header in place.
        if (overVideo) MaterialTheme.motionScheme.defaultEffectsSpec() else snap(),
        label = "headerAway",
    )
    val buttons: @Composable RowScope.() -> Unit = {
        BellButton(onNotifications)
        SearchButton(onSearch, onRecognize)
    }
    val switch: @Composable (Modifier) -> Unit = {
        SectionSwitch(
            section,
            onSection,
            it,
            if (overVideo) colors.surfaceContainerHigh.copy(alpha = 0.8f) else colors.surfaceContainerHigh,
        )
    }
    Column(
        modifier
            .graphicsLayer {
                // Moved off the screen as well, so that touches reach the video.
                translationY = -size.height * away
                alpha = 1f - away
            }.fillMaxWidth()
            .background(background)
            .windowInsetsPadding(TopAppBarDefaults.windowInsets.exclude(WindowInsets.captionBar)),
    ) {
        if (lowWindow) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(SwitchHeight).padding(start = 14.dp, end = 4.dp),
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { Brand(status) }
                switch(Modifier.padding(horizontal = 12.dp).width(360.dp))
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, content = buttons)
            }
            return@Column
        }
        Box(
            Modifier.clipToBounds().layout { measurable, constraints ->
                val line = measurable.measure(constraints)
                val shift = state.hidden.roundToInt().coerceIn(0, line.height)
                layout(line.width, line.height - shift) {
                    line.placeWithLayer(0, -shift) { alpha = 1f - shift.toFloat() / line.height }
                }
            },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().height(BrandHeight).padding(start = 14.dp, top = 4.dp, end = 4.dp),
            ) {
                Box(Modifier.weight(1f)) { Brand(status) }
                buttons()
            }
        }
        Box(Modifier.fillMaxWidth().height(SwitchHeight), contentAlignment = Alignment.TopCenter) {
            switch(Modifier.padding(start = 12.dp, top = 4.dp, end = 12.dp).widthIn(max = 560.dp))
        }
    }
}

@Composable
private fun Brand(status: AppHeaderStatus?) {
    if (status == null) {
        HomeTitle()
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        HomeTitle(showName = false)
        Text(
            status.text,
            color = if (status.isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .clip(MaterialTheme.shapes.small)
                    .then(if (status.onClick != null) Modifier.clickable(role = Role.Button, onClick = status.onClick) else Modifier)
                    .padding(8.dp),
        )
    }
}

@Composable
private fun BellButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        val unseen = YouTubeAccount.unseenNotifications
        BadgedBox(badge = {
            if (unseen > 0) {
                Badge(containerColor = YouTubeRed, contentColor = Color.White) { Text(if (unseen > 99) "99+" else "$unseen") }
            }
        }) { Icon(MegaPlayerIcons.Outlined.NotificationsNone, "Уведомления", tint = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun SearchButton(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .combinedClickable(
                    role = Role.Button,
                    onLongClickLabel = stringResource(Res.string.recognize_nearby_music).takeIf { onLongClick != null },
                    onLongClick = onLongClick,
                    onClick = onClick,
                ),
    ) {
        Icon(MegaPlayerIcons.Outlined.Search, stringResource(Res.string.search), tint = MaterialTheme.colorScheme.onSurface)
    }
}
