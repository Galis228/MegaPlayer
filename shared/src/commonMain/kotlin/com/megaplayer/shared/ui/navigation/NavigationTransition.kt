package com.megaplayer.shared.ui.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import com.megaplayer.shared.settings.AnimationStrength
import com.megaplayer.shared.settings.PageTransitionStyle
import com.megaplayer.shared.settings.Settings
import com.megaplayer.shared.settings.SwitchTransition
import kotlin.math.roundToInt
import kotlin.math.sign

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalNavSharedTransitionScope = staticCompositionLocalOf<SharedTransitionScope?> { null }

class NavOverlayCoordinates {
    var coordinates: LayoutCoordinates? = null
    var contentCoordinates: LayoutCoordinates? = null

    val radii = mutableStateMapOf<String, Dp>()
}

val LocalNavOverlayCoordinates = staticCompositionLocalOf<NavOverlayCoordinates?> { null }

val LocalNavVisibilityScope = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** How far the page under a sliding one moves, as a share of its width. */
private const val SLIDE_PARALLAX = 0.3f

@Immutable
class NavigationMotion internal constructor(
    private val scheme: MotionScheme,
    /** False when movement is reduced to nothing. */
    val animates: Boolean = true,
    private val page: PageTransitionStyle = PageTransitionStyle.SCALE_FADE,
    private val strength: AnimationStrength = AnimationStrength.EXPRESSIVE,
    private val fromCard: Boolean = true,
    private val previewsBack: Boolean = true,
    private val rtl: Boolean = false,
) {
    /** Whether opening a page moves anything. */
    val enabled: Boolean get() = animates && page != PageTransitionStyle.NONE

    /** Whether a page or a sheet follows the finger during a back gesture. */
    val followsBack: Boolean get() = animates && previewsBack
    internal val sharesElements: Boolean get() = enabled && fromCard

    internal val effectsSpec = scheme.fastEffectsSpec<Float>()
    internal val spatialSpec = scheme.fastSpatialSpec<Float>()

    // A page that crosses the whole screen must not swing past its place and show what is under its edge.
    private val slideSpec = spring(0.9f, 500f, IntOffset.VisibilityThreshold)

    private val restScale =
        when (strength) {
            AnimationStrength.CALM -> 0.98f
            AnimationStrength.EXTRA -> 0.9f
            else -> 0.96f
        }

    fun transition(
        pattern: NavigationPattern = NavigationPattern.Default,
        isPop: Boolean = false,
        origin: TransformOrigin = TransformOrigin.Center,
    ): ContentTransform {
        val expressive = pattern == NavigationPattern.Expressive
        return when {
            !enabled -> EnterTransition.None togetherWith ExitTransition.None
            fromCard && (expressive || origin != TransformOrigin.Center) -> grow(expressive, isPop, origin)
            page == PageTransitionStyle.FADE -> fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
            page == PageTransitionStyle.SLIDE -> slide(if (isPop) -1 else 1, covers = true)
            page == PageTransitionStyle.RISE -> rise(isPop)
            else -> scaleFade(spatialSpec, restScale, restScale, TransformOrigin.Center)
        }
    }

    /** The page comes out of the card at [origin] and goes back into it. */
    private fun grow(
        expressive: Boolean,
        isPop: Boolean,
        origin: TransformOrigin,
    ): ContentTransform {
        val cardScale = if (expressive) 0.8f else restScale
        return scaleFade(
            spec = if (expressive) scheme.defaultSpatialSpec() else spatialSpec,
            enterScale = if (isPop) 0.96f else cardScale,
            exitScale = if (isPop) cardScale else 0.96f,
            pivot = origin,
        )
    }

    private fun scaleFade(
        spec: FiniteAnimationSpec<Float>,
        enterScale: Float,
        exitScale: Float,
        pivot: TransformOrigin,
    ): ContentTransform =
        (scaleIn(spec, initialScale = enterScale, transformOrigin = pivot) + fadeIn(effectsSpec))
            .togetherWith(scaleOut(spec, targetScale = exitScale, transformOrigin = pivot) + fadeOut(effectsSpec))

    /** [direction] is 1 when the new content comes from the end side. With [covers] one page slides over the other. */
    private fun slide(
        direction: Int,
        covers: Boolean,
    ): ContentTransform {
        val side = if (rtl) -direction else direction
        val enterShare = if (covers && direction < 0) SLIDE_PARALLAX else 1f
        val exitShare = if (covers && direction > 0) SLIDE_PARALLAX else 1f
        return ContentTransform(
            targetContentEnter = slideInHorizontally(slideSpec) { (side * enterShare * it).roundToInt() },
            initialContentExit = slideOutHorizontally(slideSpec) { (-side * exitShare * it).roundToInt() },
            targetContentZIndex = if (covers && direction < 0) -1f else 0f,
        )
    }

    private fun rise(isPop: Boolean): ContentTransform =
        if (isPop) {
            ContentTransform(
                targetContentEnter = scaleIn(spatialSpec, initialScale = 0.95f) + fadeIn(effectsSpec),
                initialContentExit = slideOutVertically(slideSpec) { it * 3 / 5 } + fadeOut(scheme.defaultEffectsSpec()),
                targetContentZIndex = -1f,
            )
        } else {
            (slideInVertically(slideSpec) { it * 3 / 5 } + fadeIn(scheme.defaultEffectsSpec()))
                .togetherWith(scaleOut(spatialSpec, targetScale = 0.95f) + fadeOut(scheme.defaultEffectsSpec()))
        }

    /** Between things that stand side by side. [direction] is positive when the new one is nearer to the end. */
    fun switchTransition(
        style: SwitchTransition,
        direction: Int,
    ): ContentTransform =
        when {
            !animates || style == SwitchTransition.NONE -> EnterTransition.None togetherWith ExitTransition.None
            style == SwitchTransition.SLIDE && direction != 0 -> slide(direction.sign, covers = false)
            style == SwitchTransition.SCALE_FADE -> scaleFade(spatialSpec, restScale, restScale, TransformOrigin.Center)
            else -> fadeIn(effectsSpec) togetherWith fadeOut(effectsSpec)
        }

    fun predictiveBackTransition(
        pattern: NavigationPattern = NavigationPattern.Default,
        origin: TransformOrigin = TransformOrigin.Center,
    ): ContentTransform = transition(pattern, isPop = true, origin = origin)
}

@Composable
fun rememberNavigationMotion(): NavigationMotion {
    val scheme = MaterialTheme.motionScheme
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val settings = Settings.shared
    val page = settings.pageTransition
    val strength = settings.animationStrength
    val fromCard = settings.pageOpenFromCard
    val previewsBack = settings.predictiveBackAnimation
    val animates = scale > 0f
    return remember(scheme, animates, page, strength, fromCard, previewsBack, rtl) {
        NavigationMotion(scheme, animates, page, strength, fromCard, previewsBack, rtl)
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NavSharedTransitionLayout(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable () -> Unit,
) {
    val parent = LocalNavSharedTransitionScope.current
    val parentOverlay = LocalNavOverlayCoordinates.current
    if (parent != null) {
        Box(modifier.onPlaced { parentOverlay?.contentCoordinates = it }, contentAlignment = contentAlignment) { content() }
        return
    }
    val overlay = remember { NavOverlayCoordinates() }
    SharedTransitionLayout(modifier) {
        CompositionLocalProvider(
            LocalNavSharedTransitionScope provides this,
            LocalNavOverlayCoordinates provides overlay,
        ) {
            Box(
                Modifier.fillMaxSize().resetPopupSource(LocalNavigationContainerState.current).onPlaced { overlay.coordinates = it },
                contentAlignment = contentAlignment,
            ) { content() }
        }
    }
}
