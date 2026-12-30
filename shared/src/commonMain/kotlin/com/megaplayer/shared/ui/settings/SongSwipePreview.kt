package com.megaplayer.shared.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.megaplayer.shared.generated.resources.Res
import com.megaplayer.shared.generated.resources.gestures_pull_song
import com.megaplayer.shared.generated.resources.gestures_pull_song_off
import com.megaplayer.shared.generated.resources.gestures_sample_artist
import com.megaplayer.shared.generated.resources.gestures_sample_song
import com.megaplayer.shared.generated.resources.gestures_works_at
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SongSwipeAction
import com.megaplayer.shared.ui.icons.MegaPlayerIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

/** A song to pull aside. After a change of the settings it shows the new swipe by itself. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SongSwipePreview() {
    val settings = Settings.shared
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val leftToRight = LocalLayoutDirection.current == LayoutDirection.Ltr
    // Towards the end of the line is positive, as in the real list.
    val offset = remember { Animatable(0f) }
    var done by remember { mutableStateOf<SongSwipeAction?>(null) }

    fun action(value: Float) = if (value > 0f) settings.songSwipeRightAction else settings.songSwipeLeftAction

    fun allowed(value: Float) = if (!settings.swipeToSong || action(value) == SongSwipeAction.NONE) 0f else value
    val chosen = listOf(settings.swipeToSong, settings.songSwipeThresholdDp, settings.songSwipeRightAction)
    val left = settings.songSwipeLeftAction
    val shown = remember { arrayOf<Any>(chosen, left) }
    LaunchedEffect(chosen, left) {
        val before = shown.copyOf()
        shown[0] = chosen
        shown[1] = left
        val side =
            when {
                before[0] != chosen -> 1f
                before[1] != left -> -1f
                else -> 0f
            }
        if (side == 0f) return@LaunchedEffect
        done = null
        offset.animateTo(allowed(side * with(density) { 150.dp.toPx() }), tween(260))
        delay(650)
        offset.animateTo(0f, spring)
    }
    LaunchedEffect(done) {
        if (done != null) {
            delay(1_600)
            done = null
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp), verticalArrangement = Arrangement.Center) {
        val hint = if (settings.swipeToSong) Res.string.gestures_pull_song else Res.string.gestures_pull_song_off
        val song = stringResource(Res.string.gestures_sample_song)
        Text(
            done?.let { "${stringResource(it.label)}: «$song»" } ?: stringResource(hint),
            style = MaterialTheme.typography.bodyMedium,
            color = if (done != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            modifier = Modifier.padding(horizontal = 4.dp).padding(bottom = 8.dp),
        )
        Box(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(16.dp))) {
            PulledAction(offset, ::action, Modifier.matchParentSize())
            SampleSong(
                song,
                Modifier
                    .offset { IntOffset((if (leftToRight) offset.value else -offset.value).roundToInt(), 0) }
                    .draggable(
                        rememberDraggableState { delta ->
                            val moved = if (leftToRight) delta else -delta
                            scope.launch { offset.snapTo(allowed(offset.value + moved)) }
                        },
                        Orientation.Horizontal,
                        enabled = settings.swipeToSong,
                        onDragStarted = { offset.stop() },
                        onDragStopped = {
                            val reached = with(density) { abs(offset.value).toDp() } > settings.songSwipeThresholdDp.dp
                            if (reached) done = action(offset.value)
                            // Not in the scope of the drag, which ends together with it.
                            scope.launch { offset.animateTo(0f, spring) }
                        },
                    ),
            )
        }
        ThresholdMarks(settings.songSwipeThresholdDp, visible = settings.swipeToSong)
    }
}

@Composable
private fun PulledAction(
    offset: Animatable<Float, AnimationVector1D>,
    action: (Float) -> SongSwipeAction,
    modifier: Modifier = Modifier,
) {
    val thresholdDp = Settings.shared.songSwipeThresholdDp.dp
    val threshold = with(LocalDensity.current) { thresholdDp.toPx() }
    val side by remember { derivedStateOf { sign(offset.value) } }
    val reached by remember(threshold) { derivedStateOf { abs(offset.value) > threshold } }
    val roomy = with(LocalDensity.current) { 110.dp.toPx() }
    val named by remember(roomy) { derivedStateOf { abs(offset.value) > roomy } }
    if (side == 0f) return
    val shown = action(side)
    val icon = shown.icon ?: return
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(if (reached) colors.primary else colors.secondaryContainer, label = "pulledAction")
    val content = if (reached) colors.onPrimary else colors.onSecondaryContainer
    Row(
        modifier.background(background).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (side > 0f) Alignment.Start else Alignment.End),
    ) {
        Icon(icon, contentDescription = null, tint = content)
        if (named) Text(stringResource(shown.label), color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

private val SongSwipeAction.icon: ImageVector?
    get() =
        when (this) {
            SongSwipeAction.NONE -> null
            SongSwipeAction.PLAY_NEXT -> MegaPlayerIcons.AutoMirrored.Filled.PlaylistPlay
            SongSwipeAction.QUEUE -> MegaPlayerIcons.AutoMirrored.Filled.QueueMusic
            SongSwipeAction.LIKE -> MegaPlayerIcons.Outlined.FavoriteBorder
            SongSwipeAction.DOWNLOAD -> MegaPlayerIcons.Outlined.Download
            SongSwipeAction.PLAYLIST -> MegaPlayerIcons.AutoMirrored.Filled.PlaylistAdd
        }

@Composable
private fun SampleSong(
    title: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceContainerHighest)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.linearGradient(listOf(colors.primary, colors.tertiary))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(MegaPlayerIcons.Filled.MusicNote, contentDescription = null, tint = colors.onPrimary)
        }
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1)
            Text(
                stringResource(Res.string.gestures_sample_artist),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

/** How far the song has to go from either side. */
@Composable
private fun ThresholdMarks(
    thresholdDp: Int,
    visible: Boolean,
) {
    val length by animateDpAsState(thresholdDp.dp, label = "swipeThreshold")
    val alpha = animateFloatAsState(if (visible) 1f else 0f, label = "swipeThresholdMarks")
    val color = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth().padding(top = 8.dp).graphicsLayer { this.alpha = alpha.value }) {
        listOf(Alignment.TopStart, Alignment.TopEnd).forEach { side ->
            Box(Modifier.align(side).size(length.coerceAtLeast(0.dp), 3.dp).background(color, CircleShape))
        }
        Text(
            stringResource(Res.string.gestures_works_at, thresholdDp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
        )
    }
}
