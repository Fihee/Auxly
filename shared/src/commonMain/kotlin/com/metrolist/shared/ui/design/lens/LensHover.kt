package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.LensMotion
import kotlinx.coroutines.flow.collectLatest

/** How far a pointer rests on an element. Read [amount] while drawing, so that hovering never composes anything. */
@Stable
class LensHover internal constructor() {
    private val animation = Animatable(0f)

    /** From 0 (away) to 1 (the pointer is over it). */
    val amount: Float get() = animation.value.coerceIn(0f, 1f)

    internal suspend fun follow(interactions: InteractionSource) {
        val hovers = mutableSetOf<HoverInteraction.Enter>()
        interactions.interactions.collectLatest { interaction ->
            when (interaction) {
                is HoverInteraction.Enter -> hovers += interaction
                is HoverInteraction.Exit -> hovers -= interaction.enter
            }
            val target = if (hovers.isEmpty()) 0f else 1f
            if (animation.value != target) animation.animateTo(target, LensMotion.open())
        }
    }
}

@Composable
fun rememberLensHover(interactions: InteractionSource): LensHover {
    val hover = remember(interactions) { LensHover() }
    LaunchedEffect(hover, interactions) { hover.follow(interactions) }
    return hover
}

/** Lifts a card toward the pointer. */
fun Modifier.lensLift(
    hover: LensHover,
    scale: Float = 1.03f,
): Modifier =
    graphicsLayer {
        val amount = if (Settings.shared.reducesMotion) 0f else hover.amount
        scaleX = 1f + (scale - 1f) * amount
        scaleY = scaleX
    }

/** Fills a row, or brightens glass, under the pointer. */
fun Modifier.lensHoverFill(
    hover: LensHover,
    color: Color,
    shape: Shape,
): Modifier =
    drawBehind {
        val amount = hover.amount
        if (amount > 0f) drawOutline(shape.createOutline(size, layoutDirection, this), color, alpha = amount)
    }

/** Shows an element, such as a play button on a cover, only while the pointer is near. */
fun Modifier.lensHoverReveal(hover: LensHover): Modifier =
    graphicsLayer {
        alpha = hover.amount
    }
