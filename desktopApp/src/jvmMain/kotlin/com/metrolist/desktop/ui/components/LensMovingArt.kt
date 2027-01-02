/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.min
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.ui.navigation.rememberNavigationMotion

/** How much of the moving art behind the player shows, from 0 to 1. The framed cover gives way to it. Null without one. */
internal val LocalMovingArtBehindPlayer = compositionLocalOf<(() -> Float)?> { null }

/**
 * Moving art as part of a wide Lens player: it fills the space above the controls without a frame, and melts into the
 * cover colors of the background on its sides and below the title. [lyricsFraction] moves it along with the controls. It starts [topInset] higher than they do, at the top of the window.
 */
@Composable
internal fun LensMovingArt(
    lyricsFraction: Float,
    topInset: Dp,
    content: @Composable () -> Unit,
) {
    val mix by PlayerState.mix.collectAsState()
    val isMixing by remember { derivedStateOf { mix?.nextSong?.let { it.id != PlayerState.currentTrack?.id } == true } }
    // A blend of two songs shows both still covers.
    val url = PlayerState.animatedCoverUrl.takeIf { !isMixing }
    var aspectRatio by remember(url) { mutableStateOf(1f) }
    var hasFrame by remember(url) { mutableStateOf(false) }
    val shown = animateFloatAsState(if (hasFrame) 1f else 0f, tween(FADE_MILLIS), label = "movingArt")
    CompositionLocalProvider(LocalMovingArtBehindPlayer provides { shown.value }) {
        if (url != null) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val paneWidth = maxWidth / (1f + lyricsFraction)
                // Tall clips get a narrower and taller place, so that less of them is cut off.
                val isTall = aspectRatio < 0.9f
                val artWidth = min(paneWidth, maxHeight * if (isTall) TALL_ART_WIDTH else ART_WIDTH)
                val artHeight = topInset + maxHeight * if (isTall) TALL_ART_HEIGHT else ART_HEIGHT
                val clipWidth = maxOf(artWidth, artHeight * aspectRatio)
                val clipHeight = clipWidth / aspectRatio
                Box(
                    Modifier
                        .offset(x = (paneWidth - artWidth) / 2, y = -topInset)
                        .requiredSize(artWidth, artHeight)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = shown.value
                        }.drawWithCache {
                            val sides = Brush.horizontalGradient(0f to Color.Transparent, *SideFade, 1f to Color.Transparent)
                            val bottom = Brush.verticalGradient(*BottomFade)
                            // Reaches past the edge, which would otherwise keep a line of unmasked pixels.
                            val topLeft = Offset(-1f, -1f)
                            val area = Size(size.width + 2f, size.height + 2f)
                            onDrawWithContent {
                                drawContent()
                                drawRect(sides, topLeft, area, blendMode = BlendMode.DstIn)
                                drawRect(bottom, topLeft, area, blendMode = BlendMode.DstIn)
                            }
                        },
                ) {
                    AnimatedCover(
                        url = url,
                        active = PlayerState.isPlaying && !UiState.videoFullscreenObscuresPlayer && rememberNavigationMotion().enabled,
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                // Faces are in the upper half of a clip, so what does not fit is cut off at its lower end.
                                .wrapContentSize(Alignment.TopCenter, unbounded = true)
                                .offset(y = -(clipHeight - artHeight) * CUT_ABOVE)
                                .requiredSize(clipWidth, clipHeight),
                        onAspectRatio = { aspectRatio = it },
                        onFrameAvailabilityChanged = { hasFrame = it },
                    )
                }
            }
        }
        content()
    }
}

// The art covers the height down to the title, and is a little wider than tall so that square art keeps most of itself.
private const val ART_HEIGHT = 0.84f
private const val ART_WIDTH = 1.2f
private const val TALL_ART_HEIGHT = 0.94f
private const val TALL_ART_WIDTH = 0.74f

/** The share of what does not fit that is cut off at the upper end. */
private const val CUT_ABOVE = 0.12f
private const val FADE_MILLIS = 700

private val SideFade =
    arrayOf(
        0.08f to Color.Black.copy(alpha = 0.16f),
        0.18f to Color.Black.copy(alpha = 0.7f),
        0.28f to Color.Black,
        0.72f to Color.Black,
        0.82f to Color.Black.copy(alpha = 0.7f),
        0.92f to Color.Black.copy(alpha = 0.16f),
    )
private val BottomFade =
    arrayOf(
        0f to Color.Black,
        0.46f to Color.Black,
        0.58f to Color.Black.copy(alpha = 0.7f),
        0.7f to Color.Black.copy(alpha = 0.28f),
        0.82f to Color.Black.copy(alpha = 0.06f),
        1f to Color.Transparent,
    )
