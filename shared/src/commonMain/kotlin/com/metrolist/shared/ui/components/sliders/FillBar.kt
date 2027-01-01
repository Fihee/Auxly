package com.metrolist.shared.ui.components.sliders

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp

/**
 * A level drawn as a bar that fills up, without a handle. Touching it makes it taller and brighter.
 *
 * The values are read while drawing, so a moving level never recomposes the player.
 */
@Composable
internal fun FillBar(
    fraction: () -> Float,
    color: Color,
    touched: Boolean,
    modifier: Modifier = Modifier,
    bufferedFraction: () -> Float = { 0f },
    animate: Boolean = true,
) {
    val emphasis =
        animateFloatAsState(
            targetValue = if (touched) 1f else 0f,
            animationSpec = if (animate) spring(stiffness = Spring.StiffnessMediumLow) else snap(),
            label = "fillBarEmphasis",
        )
    val outline = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(TouchedHeight)) {
        val barHeight = lerp(RestingHeight, TouchedHeight, emphasis.value.coerceIn(0f, 1f)).toPx()
        val top = (size.height - barHeight) / 2f
        val filled = fraction().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        val buffered = bufferedFraction().takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0f
        outline.rewind()
        outline.addRoundRect(RoundRect(0f, top, size.width, top + barHeight, CornerRadius(barHeight / 2f)))
        clipPath(outline) {
            drawRect(color.copy(alpha = color.alpha * TRACK_ALPHA))
            if (buffered > filled) {
                drawRect(
                    color = color.copy(alpha = color.alpha * BUFFERED_ALPHA),
                    topLeft = Offset(size.width * filled, 0f),
                    size = Size(size.width * (buffered - filled), size.height),
                )
            }
            drawRect(
                color =
                    color.copy(
                        alpha = color.alpha * (RESTING_FILL_ALPHA + (1f - RESTING_FILL_ALPHA) * emphasis.value.coerceIn(0f, 1f)),
                    ),
                size = Size(size.width * filled, size.height),
            )
        }
    }
}

private val RestingHeight = 7.dp
private val TouchedHeight = 12.dp
private const val TRACK_ALPHA = 0.24f
private const val BUFFERED_ALPHA = 0.14f
private const val RESTING_FILL_ALPHA = 0.72f
