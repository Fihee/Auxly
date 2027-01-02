package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.LocalIsTv

/** Whether shared screens use the Lens look. Where television differs, ask [usesLensTvLook] first. */
@Composable
@ReadOnlyComposable
fun usesLensLook(): Boolean = Settings.shared.usesLensLook

/** Whether the television screens use the Lens look. */
@Composable
@ReadOnlyComposable
fun usesLensTvLook(): Boolean = Settings.shared.usesLensLook && LocalIsTv.current

/**
 * Liquid Glass: shows [backdrop] blurred, bent at the rim and lit from above, behind whatever this modifier is on.
 *
 * Use it for what floats over content, such as bars, round buttons, menus and sheets. Lists, cards and covers stay plain.
 *
 * @param tint A color the glass takes on, for a selected or main action. Its alpha says how strongly.
 * @param highlighted Brighter glass, for a selected or focused part.
 * @param dark Whether the glass is dark with light text on it. The player decides by its cover, not by the theme.
 * @param blur How soft the content behind the glass gets. Glass with a lot of text on it needs more than a bar.
 * @param light How far a touch lights the glass up, from 0 to 1. Only drawing reads it, so it can change on every frame.
 */
@Composable
fun Modifier.lensGlass(
    shape: Shape,
    tint: Color = Color.Unspecified,
    highlighted: Boolean = false,
    backdrop: LensBackdrop? = LocalLensBackdrop.current,
    light: () -> Float = NoLight,
    dark: Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
    blur: Dp = if (dark) LensDarkGlassBlur else LensGlassBlur,
): Modifier {
    // A television draws still colors at their own place, which costs no blur while a page scrolls.
    val scheme = MaterialTheme.colorScheme
    val strength = lensGlassStrength()
    val base =
        if (dark == (scheme.surface.luminance() < 0.5f)) {
            lensGlassColor()
        } else if (dark) {
            DarkGlass
        } else {
            Color.White
        }
    val colors =
        remember(base, scheme.surface, scheme.onSurface, dark, tint, highlighted, strength) {
            val fill =
                if (dark) {
                    // A neutral gray that stays visible on a black page, yet lets the picture behind it through.
                    lerp(DarkGlass, Color.White, if (highlighted) 0.5f else strength.between(0.24f, 0.24f, 0f))
                        .copy(alpha = strength.between(0.2f, 0.42f, 0.86f))
                } else {
                    val alpha = strength.between(0.4f, 0.62f, 0.92f)
                    Color.White.copy(alpha = if (highlighted) alpha + (1f - alpha) * 0.42f else alpha)
                }
            val solid = if (dark && highlighted) lerp(base, Color.White, 0.14f) else base
            LensGlassColors(
                page = scheme.surface,
                fill = if (tint.isSpecified) tint.compositeOver(fill) else fill,
                solidFill = (if (tint.isSpecified) tint.compositeOver(solid) else solid).copy(alpha = 1f),
                solidEdge = (if (dark) Color.White else Color.Black).copy(alpha = 0.12f),
                dark = dark,
            )
        }
    return this then
        LensGlassElement(
            shape = shape,
            colors = colors,
            backdrop = backdrop.takeIf { Settings.shared.drawsLensGlass },
            // More tinted glass is also less clear.
            blur = blur * strength.between(0.5f, 1f, 2.8f),
            light = light,
        )
}

/** Glass tint from the settings, from 0 for the clearest to 1. */
internal fun lensGlassStrength(): Float = Settings.shared.lensGlassTint.coerceIn(0f, 100f) / 100f

/** From [clear] over [middle], the default, to [tinted]. */
internal fun Float.between(
    clear: Float,
    middle: Float,
    tinted: Float,
): Float = if (this < 0.5f) clear + (middle - clear) * this * 2f else middle + (tinted - middle) * (this - 0.5f) * 2f

/** The room beside the tab bar and the mini player, as measured in Apple Music. */
internal val LensBarSideGap = 16.dp

/** Dark glass over a cover in the light theme. */
private val DarkGlass = Color(0xFF1C1C1E)

private val NoLight = { 0f }

/** The solid color that stands in for glass. */
@Composable
fun lensGlassColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) scheme.surfaceContainerHigh.compositeOver(scheme.surface) else scheme.surface
}

/** The tint of panes beside the page, such as the sidebar and the queue. Nothing scrolls below them, so they are fuller than a bar. */
@Composable
@ReadOnlyComposable
fun lensPaneTint(): Color {
    val scheme = MaterialTheme.colorScheme
    return if (scheme.surface.luminance() < 0.5f) scheme.surfaceContainerLow else scheme.surfaceContainer
}

/** The light that catches the upper edge of the glass and fades toward the lower one. */
@Composable
fun lensGlassBorder(): BorderStroke {
    val scheme = MaterialTheme.colorScheme
    val colors =
        if (scheme.surface.luminance() < 0.5f) {
            listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.1f))
        } else {
            listOf(Color.Black.copy(alpha = 0.06f), Color.Black.copy(alpha = 0.12f))
        }
    return BorderStroke(0.5.dp, Brush.verticalGradient(colors))
}

/** The shadow under the floating bars. Dark pages get none: it would not show there, yet every scrolled frame would blur it again. */
@Composable
fun lensGlassElevation(): Dp = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.dp else 8.dp

/** The flat, see-through fill of buttons and chips that belong to the page, which lets the colors of the cover through. */
@Composable
@ReadOnlyComposable
fun lensFlatColor(): Color {
    val scheme = MaterialTheme.colorScheme
    return scheme.onSurface.copy(alpha = if (scheme.surface.luminance() < 0.5f) 0.14f else 0.07f)
}
