/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.lensPaneTint
import com.metrolist.shared.ui.design.lens.onLensBackdrop
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.theme.LensMotion

private val LensPaneShape = RoundedCornerShape(24.dp)

/**
 * The ground of a pane beside the page. The Lens look makes it glass, or leaves it out [onPlayer], where the pane
 * sits straight on the cover colors of the full player.
 */
@Composable
internal fun SidePaneSurface(
    color: Color,
    modifier: Modifier = Modifier,
    onPlayer: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!usesLensLook()) {
        Surface(
            modifier = modifier.fillMaxHeight(),
            shape = RoundedCornerShape(16.dp),
            color = color,
            tonalElevation = 1.dp,
            content = content,
        )
        return
    }
    val scheme = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = if (onPlayer) scheme.onLensBackdrop() else scheme) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Box(
                modifier
                    .fillMaxHeight()
                    .then(
                        if (onPlayer) Modifier else Modifier.lensGlass(LensPaneShape, tint = lensPaneTint()),
                    ).clip(LensPaneShape),
            ) { content() }
        }
    }
}

/** With the Lens look a pane grows out of its button on the player bar, in the lower corner. */
internal fun paneEnter(): EnterTransition =
    expandHorizontally(LensMotion.morph(IntSize.VisibilityThreshold), expandFrom = Alignment.End, clip = false) +
        scaleIn(LensMotion.morph(), PANE_START_SCALE, PaneOrigin) +
        fadeIn(tween(PANE_FADE_IN))

internal fun paneExit(): ExitTransition =
    shrinkHorizontally(LensMotion.morph(IntSize.VisibilityThreshold), shrinkTowards = Alignment.End, clip = false) +
        scaleOut(LensMotion.morph(), PANE_START_SCALE, PaneOrigin) +
        fadeOut(tween(PANE_FADE_OUT))

private val PaneOrigin = TransformOrigin(0.8f, 1f)
private const val PANE_START_SCALE = 0.7f
private const val PANE_FADE_IN = 180
private const val PANE_FADE_OUT = 140
