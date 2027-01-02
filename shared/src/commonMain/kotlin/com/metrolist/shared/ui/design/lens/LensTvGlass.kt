package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.theme.solidGlass

/** The bright upper edge of a glass shape that fades toward the lower one. */
internal fun DrawScope.drawGlassRim(
    shape: Shape,
    ink: Color,
    strength: Float = 1f,
) {
    val width = 1.dp.toPx()
    if (size.minDimension <= width * 2) return
    inset(width / 2) {
        drawOutline(
            shape.createOutline(size, layoutDirection, this),
            Brush.verticalGradient(
                0f to ink.copy(alpha = 0.55f * strength),
                0.5f to ink.copy(alpha = 0.14f * strength),
                1f to ink.copy(alpha = 0.26f * strength),
            ),
            style = Stroke(width),
        )
    }
}

/**
 * Thick glass for what floats over a television page: the small player, menus and windows.
 *
 * It shows the colors behind the page at its own place on the screen, brighter than the page does. The page's own content
 * stays hidden, which keeps text readable and needs no blur while the page scrolls.
 */
@Composable
fun Modifier.lensTvGlass(shape: Shape): Modifier {
    val ambience = LocalLensTvAmbience.current ?: return this
    val scheme = MaterialTheme.colorScheme
    val ink = scheme.onSurface
    val dark = scheme.surface.luminance() < 0.5f
    val base = if (dark) Color(0xFF1B1C23) else Color.White
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { if (it.isAttached) origin = it.positionOnScreen() }
        .drawWithCache {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
            val sheen =
                Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (dark) 0.16f else 0.5f),
                    1f to Color.White.copy(alpha = if (dark) 0.05f else 0.2f),
                    endY = minOf(size.height, 120.dp.toPx()),
                )
            onDrawBehind {
                clipPath(path) {
                    with(ambience) { drawAmbience(base, shade = if (dark) 0.42f else 0.6f, origin = origin) }
                    drawRect(sheen)
                }
                drawGlassRim(shape, if (dark) Color.White else ink)
            }
        }
}

/** Hides what is below with the same colors the page has, for bars that stay while the page scrolls under them. */
@Composable
fun Modifier.lensTvBackdrop(enabled: Boolean = true): Modifier {
    val ambience = LocalLensTvAmbience.current ?: return this
    if (!enabled) return this
    val surface = MaterialTheme.colorScheme.surface
    var origin by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { if (it.isAttached) origin = it.positionOnScreen() }
        .drawBehind {
            clipRect {
                with(ambience) { drawAmbience(surface.copy(alpha = 1f), ambienceShade(surface.luminance() < 0.5f), origin) }
            }
        }
}

/** The clear colors of the page, for glass inside a window that got solid ones. */
private val LocalLensTvClearColors = staticCompositionLocalOf<ColorScheme?> { null }

/** Gives a television window without glass of its own solid colors, because the page would show through clear ones. */
@Composable
internal fun LensTvSolidColors(content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    if (LocalLensTvAmbience.current == null || LocalLensTvClearColors.current != null) {
        content()
        return
    }
    CompositionLocalProvider(LocalLensTvClearColors provides scheme) {
        LensTvColors(remember(scheme) { scheme.solidGlass() }, content)
    }
}

/** Makes what lies on [lensTvGlass] clear again inside a window with [LensTvSolidColors]. */
@Composable
internal fun LensTvClearColors(content: @Composable () -> Unit) {
    val scheme = LocalLensTvClearColors.current
    if (scheme == null) {
        content()
    } else {
        CompositionLocalProvider(LocalLensTvClearColors provides null) { LensTvColors(scheme, content) }
    }
}

@Composable
private fun LensTvColors(
    scheme: ColorScheme,
    content: @Composable () -> Unit,
) {
    // The theme would bring back the indication without the glass focus.
    val indication = LocalIndication.current
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalIndication provides indication, content = content)
    }
}
