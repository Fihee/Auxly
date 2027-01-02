package com.metrolist.shared.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import com.metrolist.shared.settings.Settings
import kotlin.math.PI

/**
 * The springs of the Lens look. A spring keeps its speed when it is interrupted, so a movement can turn around halfway.
 * Each one becomes shorter and stops bouncing in compatibility mode, and does nothing when motion is reduced.
 * See docs/lens-motion.md for where the numbers come from.
 */
object LensMotion {
    /** Glass that changes its place or shape: menus, the tab bar and the moving highlight. */
    fun <T> morph(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = spatial(MORPH, visibilityThreshold)

    /** Something large that a tap opens, such as the player or an album. It stops without a bounce. */
    fun <T> open(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = spatial(OPEN, visibilityThreshold)

    /** Lets go after a swipe. Start it with the finger's speed. */
    fun <T> release(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = spatial(RELEASE, visibilityThreshold)

    /** Stays close behind a moving finger. */
    fun <T> follow(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = spatial(FOLLOW, visibilityThreshold)

    /** Glass that swells under a finger and settles again. */
    fun <T> press(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = spatial(PRESS, visibilityThreshold)

    /** The focused item on a television. Quick enough to keep up with a held remote button. */
    fun <T> focus(visibilityThreshold: T? = null): FiniteAnimationSpec<T> = spatial(FOCUS, visibilityThreshold)

    private fun <T> spatial(
        spring: LensSpring,
        visibilityThreshold: T?,
    ): FiniteAnimationSpec<T> =
        when {
            Settings.shared.reducesMotion -> snap()
            Settings.shared.usesCompatibilityMode -> spring.calm().spec(visibilityThreshold)
            else -> spring.spec(visibilityThreshold)
        }
}

/** A spring in Apple's terms: about how many seconds it needs, and how much it overshoots (1 does not). */
internal data class LensSpring(
    val response: Float,
    val damping: Float,
) {
    fun calm() = LensSpring(response * CALM_RESPONSE, 1f)

    fun <T> spec(visibilityThreshold: T? = null): FiniteAnimationSpec<T> {
        val frequency = 2 * PI.toFloat() / response
        return spring(damping, frequency * frequency, visibilityThreshold)
    }
}

private const val CALM_RESPONSE = 0.7f

internal val MORPH = LensSpring(response = 0.42f, damping = 0.82f)
internal val OPEN = LensSpring(response = 0.42f, damping = 1f)
private val RELEASE = LensSpring(response = 0.42f, damping = 0.8f)
private val FOLLOW = LensSpring(response = 0.15f, damping = 0.86f)
private val PRESS = LensSpring(response = 0.25f, damping = 0.7f)
internal val QUICK = LensSpring(response = 0.3f, damping = 0.86f)
private val FOCUS = LensSpring(response = 0.2f, damping = 1f)
