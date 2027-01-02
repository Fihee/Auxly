@file:OptIn(ExperimentalMaterial3Api::class)

package com.metrolist.shared.ui.components.controls

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.theme.LensMotion
import androidx.compose.material3.Slider as MaterialSlider

/** Material's slider. In the Lens look it has a thin track and a white knob that swells while it is held. The player's seek bar does not use it. */
@Composable
fun Slider(
    state: SliderState,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    thumb: (@Composable (SliderState) -> Unit)? = null,
    track: (@Composable (SliderState) -> Unit)? = null,
) {
    val lens = usesLensLook()
    MaterialSlider(
        state = state,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        thumb =
            thumb ?: {
                if (lens) {
                    LensSliderKnob(
                        interactionSource,
                        enabled,
                    )
                } else {
                    SliderDefaults.Thumb(interactionSource, colors = colors, enabled = enabled)
                }
            },
        track =
            track ?: { sliderState ->
                if (lens) {
                    LensSliderTrack(sliderState, enabled)
                } else {
                    SliderDefaults.Track(colors = colors, enabled = enabled, sliderState = sliderState)
                }
            },
    )
}

@Composable
fun Slider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    if (!usesLensLook()) {
        MaterialSlider(value, onValueChange, modifier, enabled, valueRange, steps, onValueChangeFinished, colors, interactionSource)
        return
    }
    val state = remember(steps, valueRange) { SliderState(value, steps, valueRange) }
    state.value = value
    Slider(state, onValueChange, modifier, enabled, onValueChangeFinished, colors, interactionSource)
}

@Composable
private fun LensSliderKnob(
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val dragged by interactionSource.collectIsDraggedAsState()
    val swell =
        animateFloatAsState(
            if (enabled && (pressed || dragged)) 1.22f else 1f,
            LensMotion.press(),
            label = "sliderKnob",
        )
    Spacer(
        Modifier
            .graphicsLayer {
                scaleX = swell.value
                scaleY = swell.value
            }.size(34.dp, 22.dp)
            .shadow(3.dp, CircleShape)
            .drawBehind { drawRoundRect(if (enabled) Color.White else Color.LightGray, cornerRadius = CornerRadius(size.height / 2)) }
            .focusOutline(CircleShape),
    )
}

@Composable
private fun LensSliderTrack(
    state: SliderState,
    enabled: Boolean,
) {
    val active = lensAccentFill()
    val rest = lensFill(strong = true)
    Spacer(
        Modifier
            .alpha(if (enabled) 1f else 0.4f)
            .fillMaxWidth()
            .height(6.dp)
            .drawBehind {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(rest, cornerRadius = radius)
                val range = state.trackRange
                val share = ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
                val width = (size.width * share).coerceAtLeast(size.height)
                val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - width
                drawRoundRect(active, Offset(x, 0f), Size(width, size.height), radius)
            },
    )
}
