package com.megaplayer.shared.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import com.megaplayer.shared.settings.AnimationStrength
import com.megaplayer.shared.settings.ReduceMotionMode
import com.megaplayer.shared.settings.Settings

/** The phone's own animation scale. It is 0 when the system removes animations. */
object SystemMotion {
    var durationScale by mutableFloatStateOf(1f)
}

/** How much longer than designed an animation takes, or 0 to jump straight to its end. */
internal fun motionDurationScale(
    mode: ReduceMotionMode,
    systemScale: Float,
    speed: Float,
): Float =
    when (mode) {
        ReduceMotionMode.ALWAYS -> 0f
        ReduceMotionMode.SYSTEM -> systemScale / speed.coerceIn(0.5f, 2f)
        ReduceMotionMode.NEVER -> (if (systemScale > 0f) systemScale else 1f) / speed.coerceIn(0.5f, 2f)
    }

/** Installed in every window's recomposer, so one setting reaches every Compose animation, those of the libraries too. */
object AppMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float
        get() = motionDurationScale(Settings.shared.reduceMotionMode, SystemMotion.durationScale, Settings.shared.animationSpeed)
}

fun isMotionReduced(): Boolean = AppMotionDurationScale.scaleFactor == 0f

@Composable
fun rememberReducedMotion(): Boolean = isMotionReduced()

@Composable
fun rememberAppMotionScheme(): MotionScheme {
    val strength = Settings.shared.animationStrength
    return remember(strength) { appMotionScheme(strength) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun appMotionScheme(strength: AnimationStrength): MotionScheme =
    when (strength) {
        AnimationStrength.CALM -> SpringMotionScheme(MotionSpring(1f, 450f), MotionSpring(1f, 900f), MotionSpring(1f, 200f))
        AnimationStrength.STANDARD -> MotionScheme.standard()
        AnimationStrength.EXPRESSIVE -> MotionScheme.expressive()
        AnimationStrength.EXTRA -> SpringMotionScheme(MotionSpring(0.68f, 340f), MotionSpring(0.55f, 700f), MotionSpring(0.7f, 180f))
    }

private class MotionSpring(
    val damping: Float,
    val stiffness: Float,
)

/** Only movement differs from the Material schemes. Colour and alpha keep their springs, which never overshoot. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Stable
private class SpringMotionScheme(
    private val default: MotionSpring,
    private val fast: MotionSpring,
    private val slow: MotionSpring,
) : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> = spring(default.damping, default.stiffness)

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = spring(fast.damping, fast.stiffness)

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> = spring(slow.damping, slow.stiffness)

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 1600f)

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 3800f)

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> = spring(1f, 800f)
}
