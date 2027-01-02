@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components.controls

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.usesLensLook
import androidx.compose.material3.LinearProgressIndicator as MaterialLinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator as MaterialLinearWavyProgressIndicator

@Composable
fun LinearWavyProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    if (usesLensLook()) {
        LensProgressBar(progress, modifier, color, trackColor)
    } else {
        MaterialLinearWavyProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = color.takeOrElse { WavyProgressIndicatorDefaults.indicatorColor },
            trackColor = trackColor.takeOrElse { WavyProgressIndicatorDefaults.trackColor },
        )
    }
}

@Composable
fun LinearWavyProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    if (usesLensLook()) {
        LensBusyBar(modifier, color, trackColor)
    } else {
        MaterialLinearWavyProgressIndicator(
            modifier = modifier,
            color = color.takeOrElse { WavyProgressIndicatorDefaults.indicatorColor },
            trackColor = trackColor.takeOrElse { WavyProgressIndicatorDefaults.trackColor },
        )
    }
}

@Composable
fun LinearProgressIndicator(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    if (usesLensLook()) {
        LensProgressBar(progress, modifier, color, trackColor)
    } else {
        MaterialLinearProgressIndicator(
            progress = progress,
            modifier = modifier,
            color = color.takeOrElse { ProgressIndicatorDefaults.linearColor },
            trackColor = trackColor.takeOrElse { ProgressIndicatorDefaults.linearTrackColor },
        )
    }
}

@Composable
fun LinearProgressIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    trackColor: Color = Color.Unspecified,
) {
    if (usesLensLook()) {
        LensBusyBar(modifier, color, trackColor)
    } else {
        MaterialLinearProgressIndicator(
            modifier = modifier,
            color = color.takeOrElse { ProgressIndicatorDefaults.linearColor },
            trackColor = trackColor.takeOrElse { ProgressIndicatorDefaults.linearTrackColor },
        )
    }
}

/** A plain capsule that fills up. A height in [modifier] replaces the usual one. */
@Composable
private fun LensProgressBar(
    progress: () -> Float,
    modifier: Modifier,
    color: Color,
    trackColor: Color,
) {
    val fill = color.takeOrElse { lensAccentFill() }
    val track = trackColor.takeOrElse { lensFill() }
    Spacer(
        modifier
            .semantics(mergeDescendants = true) {
                progressBarRangeInfo = ProgressBarRangeInfo(progress().takeIf { !it.isNaN() }?.coerceIn(0f, 1f) ?: 0f, 0f..1f)
            }.width(240.dp)
            .height(6.dp)
            .clip(CircleShape)
            .drawBehind {
                drawRect(track)
                val length = size.width * (progress().takeIf { !it.isNaN() } ?: 0f).coerceIn(0f, 1f)
                val start = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - length
                drawRoundRect(fill, Offset(start, 0f), Size(length, size.height), CornerRadius(size.height / 2))
            },
    )
}

/** A soft light that sweeps back and forth while the end isn't known. */
@Composable
private fun LensBusyBar(
    modifier: Modifier,
    color: Color,
    trackColor: Color,
) {
    val fill = color.takeOrElse { lensAccentFill() }
    val track = trackColor.takeOrElse { lensFill() }
    val sweep =
        rememberInfiniteTransition().animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        )
    Spacer(
        modifier
            .progressSemantics()
            .width(240.dp)
            .height(6.dp)
            .clip(CircleShape)
            .drawBehind {
                drawRect(track)
                val length = size.width * 0.34f
                drawRoundRect(
                    fill,
                    Offset((size.width - length) * sweep.value, 0f),
                    Size(length, size.height),
                    CornerRadius(size.height / 2),
                )
            },
    )
}
