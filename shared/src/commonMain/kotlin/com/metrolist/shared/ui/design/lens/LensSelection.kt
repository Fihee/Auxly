package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.controls.Checkbox
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlin.math.floor

/** Marks a chosen row: the round check of the Lens look, or the stock checkbox in the other look. */
@Composable
fun SelectionCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    if (!usesLensLook()) {
        Checkbox(checked, onCheckedChange, modifier)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val touch =
        if (onCheckedChange != null) {
            Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange)
        } else {
            Modifier
        }
    Box(
        modifier =
            modifier
                .then(touch)
                .size(24.dp)
                .then(
                    if (checked) {
                        Modifier.background(scheme.primary, CircleShape)
                    } else {
                        Modifier.border(1.5.dp, scheme.onSurfaceVariant.copy(alpha = 0.6f), CircleShape)
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(MetrolistIcons.Default.Check, contentDescription = null, Modifier.size(16.dp), tint = scheme.onPrimary)
    }
}

private const val SPINNER_SPOKES = 8

/** The quiet wheel of spokes that says something is loading. It only draws again, nothing is laid out while it turns. */
@Composable
internal fun LensSpinner(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    running: Boolean = true,
) {
    if (!running) {
        Box(modifier, contentAlignment = Alignment.Center) { Spokes(color) { 0f } }
        return
    }
    val turn =
        rememberInfiniteTransition(label = "Loading").animateFloat(
            initialValue = 0f,
            targetValue = SPINNER_SPOKES.toFloat(),
            animationSpec = infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
            label = "Loading",
        )
    Box(modifier, contentAlignment = Alignment.Center) { Spokes(color) { turn.value } }
}

@Composable
private fun Spokes(
    color: Color,
    turn: () -> Float,
) {
    Box(
        Modifier.size(26.dp).drawBehind {
            val lead = floor(turn()).toInt() % SPINNER_SPOKES
            repeat(SPINNER_SPOKES) { spoke ->
                val age = (lead - spoke + SPINNER_SPOKES) % SPINNER_SPOKES
                rotate(spoke * 360f / SPINNER_SPOKES) {
                    drawLine(
                        color = color,
                        start = Offset(center.x, size.height * 0.04f + 1.5.dp.toPx()),
                        end = Offset(center.x, size.height * 0.27f),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        alpha = 1f - 0.8f * age / (SPINNER_SPOKES - 1),
                    )
                }
            }
        },
    )
}

/** A thin line that fills as a file arrives, or stays faint while its size is unknown. */
@Composable
fun LensProgressLine(
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val semantics =
        Modifier.semantics {
            progressBarRangeInfo = progress?.let { ProgressBarRangeInfo(it, 0f..1f) } ?: ProgressBarRangeInfo.Indeterminate
        }
    Box(
        modifier.then(semantics).fillMaxWidth().height(3.dp).drawBehind {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(scheme.onSurface.copy(alpha = 0.18f), cornerRadius = radius)
            if (progress != null) drawRoundRect(scheme.primary, size = Size(size.width * progress, size.height), cornerRadius = radius)
        },
    )
}
