@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.controls

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.usesLensLook
import androidx.compose.material3.LoadingIndicator as MaterialLoadingIndicator

private const val SPOKES = 8

@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    if (usesLensLook()) {
        LensSpinner(modifier, color)
    } else {
        MaterialLoadingIndicator(modifier, color.takeOrElse { LoadingIndicatorDefaults.indicatorColor })
    }
}

/** Fading spokes that turn one step at a time. Only eight frames a turn are drawn, so waiting costs almost nothing. */
@Composable
internal fun LensSpinner(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    val ink = color.takeOrElse { MaterialTheme.colorScheme.onSurfaceVariant }
    val turn =
        rememberInfiniteTransition(label = "spinner")
            .animateFloat(
                0f,
                SPOKES.toFloat(),
                infiniteRepeatable(tween(durationMillis = 900, easing = LinearEasing)),
                label = "spinnerTurn",
            )
    Spacer(
        modifier
            .progressSemantics()
            .size(28.dp)
            .graphicsLayer { rotationZ = turn.value.toInt() * 360f / SPOKES }
            .drawBehind { drawSpokes(ink, 1f) },
    )
}

/** The spokes appear one after another while a page is pulled down. */
@Composable
internal fun LensSpinner(
    progress: () -> Float,
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Spacer(modifier.size(28.dp).drawBehind { drawSpokes(ink, progress().coerceIn(0f, 1f)) })
}

private fun DrawScope.drawSpokes(
    color: Color,
    shown: Float,
) {
    val radius = size.minDimension / 2
    val line = radius * 0.2f
    repeat(SPOKES) { index ->
        if (index < shown * SPOKES) {
            rotate(index * 360f / SPOKES) {
                drawLine(
                    color = color,
                    start = Offset(center.x, center.y - radius * 0.48f),
                    end = Offset(center.x, center.y - radius + line / 2),
                    strokeWidth = line,
                    cap = StrokeCap.Round,
                    alpha = if (shown < 1f) 0.8f else 0.2f + 0.8f * index / (SPOKES - 1),
                )
            }
        }
    }
}
