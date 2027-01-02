package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.LensMotion
import com.metrolist.shared.ui.utils.supportsNativeBlur

private const val SWAP_SCALE = 0.6f

/** Changes a small element into another one, such as play into pause: the old one blurs away while the new one sharpens. */
@Composable
fun <T> LensSwap(
    target: T,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 6.dp,
    contentKey: (T) -> Any? = { it },
    content: @Composable (T) -> Unit,
) {
    val first = remember { target }
    var hasChanged by remember { mutableStateOf(false) }
    if (contentKey(target) != contentKey(first)) hasChanged = true
    // Long lists hold one per row, and most never change while they are on screen, so the animation waits for a change.
    if (!hasChanged) {
        Box(modifier, contentAlignment = Alignment.Center) { content(target) }
        return
    }
    val state = remember { MutableTransitionState(first) }
    state.targetState = target
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val calm = Settings.shared.usesCompatibilityMode
    val blurs = !calm && supportsNativeBlur() && Settings.shared.allowsLiveBlur
    val startScale = if (calm) 1f else SWAP_SCALE
    rememberTransition(state, label = "lensSwap").AnimatedContent(
        modifier = modifier,
        transitionSpec = {
            (fadeIn(effects) + scaleIn(LensMotion.morph(), startScale))
                .togetherWith(fadeOut(effects) + scaleOut(LensMotion.morph(), startScale))
                .using(SizeTransform(clip = false) { _, _ -> LensMotion.morph(IntSize.VisibilityThreshold) })
        },
        contentAlignment = Alignment.Center,
        contentKey = contentKey,
    ) { state ->
        if (blurs) {
            val blur = transition.animateFloat({ effects }, label = "lensSwapBlur") { if (it == EnterExitState.Visible) 0f else 1f }
            Box(
                Modifier.graphicsLayer {
                    val radius = blurRadius.toPx() * blur.value
                    if (radius >= 1f) renderEffect = BlurEffect(radius, radius, TileMode.Decal)
                },
            ) { content(state) }
        } else {
            content(state)
        }
    }
}

/** Lets a row appear, leave and make room. Give the item a stable key. */
@Composable
fun LazyItemScope.lensItemMotion(): Modifier =
    Modifier.animateItem(
        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        placementSpec = LensMotion.morph(IntOffset.VisibilityThreshold),
        fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    )

/** Lets a grid cell appear, leave and make room. Give the item a stable key. */
@Composable
fun LazyGridItemScope.lensItemMotion(): Modifier =
    Modifier.animateItem(
        fadeInSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
        placementSpec = LensMotion.morph(IntOffset.VisibilityThreshold),
        fadeOutSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    )
