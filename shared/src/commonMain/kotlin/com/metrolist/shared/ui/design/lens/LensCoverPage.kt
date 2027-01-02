package com.metrolist.shared.ui.design.lens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.opaqueSurface

/** The cover colors of the page around, so nested content does not paint them again. */
private val LocalLensCover = compositionLocalOf<LensCover?> { null }

@Stable
private class LensCover(
    val art: LensArt,
) {
    var size by mutableStateOf(IntSize.Zero)
}

/**
 * A page about one album or playlist, in the colors of its cover at [url]. Everything on it is see-through: text in plain
 * black or white, buttons in a veil of the same, and the floating ones in glass over the cover colors.
 *
 * [modifier] is for the content; the colors reach the edges of the page regardless of its padding. Inside another cover page,
 * and outside the Lens look, this is a plain box.
 */
@Composable
fun LensCoverPage(
    url: String?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    if (usesLensTvLook()) LensTvPageArtwork(url)
    if (!usesLensLook() || usesLensTvLook() || LocalLensCover.current != null) {
        Box(modifier, content = content)
        return
    }
    val art = rememberLensArt(url)
    val cover = remember(art) { LensCover(art) }
    val scheme = MaterialTheme.colorScheme
    val highContrast = Settings.shared.usesHighContrast
    MaterialTheme(colorScheme = remember(scheme, highContrast) { scheme.overCover(highContrast) }) {
        CompositionLocalProvider(
            LocalLensCover provides cover,
            LocalLensBackdrop provides rememberLensArtBackdrop(art),
            LocalContentColor provides scheme.onSurface,
        ) {
            Box(Modifier.fillMaxSize().onSizeChanged { cover.size = it }.lensArtBackground(art)) {
                Box(modifier, content = content)
            }
        }
    }
}

/**
 * Lets the list fade away under the bar at the top of a [LensCoverPage] once [scrolled], instead of meeting a solid bar.
 * Only the bar's own area is painted in a layer, so scrolling the list stays cheap.
 */
@Composable
fun Modifier.lensCoverBar(scrolled: () -> Boolean): Modifier {
    if (usesLensTvLook()) return lensTvBackdrop(enabled = scrolled())
    val cover = LocalLensCover.current ?: return this
    val shade = lensArtShade()
    val surface = MaterialTheme.colorScheme.surface
    return drawWithContent {
        if (scrolled() && cover.size != IntSize.Zero) {
            val fade = 20.dp.toPx()
            val height = size.height + fade
            val area = Size(size.width, height)
            drawIntoCanvas { canvas ->
                canvas.saveLayer(Rect(Offset.Zero, area), Paint())
                drawLensArtBackground(cover.art, surface, shade, cover.size.toSize())
                drawRect(
                    Brush.verticalGradient(0.55f to Color.Black, 1f to Color.Transparent, startY = 0f, endY = height),
                    size = area,
                    blendMode = BlendMode.DstIn,
                )
                canvas.restore()
            }
        }
        drawContent()
    }
}

private fun ColorScheme.overCover(highContrast: Boolean): ColorScheme {
    val ink = if (surface.luminance() < 0.5f) Color.White else Color.Black
    val dark = ink == Color.White
    val muted =
        ink.copy(
            alpha =
                if (highContrast) {
                    1f
                } else if (dark) {
                    0.72f
                } else {
                    0.66f
                },
        )
    val veil = ink.copy(alpha = if (dark) 0.14f else 0.08f)
    return copy(
        // The accent belongs to the app, not to this cover, and would fight its colors.
        primary = ink,
        onPrimary = surface,
        onSurface = ink,
        onBackground = ink,
        onSurfaceVariant = muted,
        secondaryContainer = veil,
        onSecondaryContainer = ink,
        surfaceContainerLow = ink.copy(alpha = if (dark) 0.08f else 0.05f),
        surfaceContainerHigh = veil,
        surfaceContainerHighest = ink.copy(alpha = if (dark) 0.18f else 0.11f),
        outline = ink.copy(alpha = if (highContrast) 1f else 0.34f),
        outlineVariant = ink.copy(alpha = if (highContrast) 0.6f else 0.14f),
    )
}

/**
 * A page in one flat color taken from the picture at [url], for pages where that picture itself melts into the background.
 * Outside the Lens look the page keeps its colors.
 */
@Composable
internal fun LensTintedPage(
    url: String?,
    content: @Composable () -> Unit,
) {
    if (usesLensTvLook()) LensTvPageArtwork(url)
    if (!usesLensLook() || usesLensTvLook()) {
        content()
        return
    }
    val art = rememberLensArt(url)
    val scheme = MaterialTheme.colorScheme
    val highContrast = Settings.shared.usesHighContrast
    val image = art.current
    val colors =
        remember(scheme, highContrast, image) {
            val dark = scheme.surface.luminance() < 0.5f
            val page = if (image == null) scheme.surface else lerp(scheme.surface, image.averageColor(), if (dark) 0.34f else 0.26f)
            scheme.copy(surface = page, background = page).overCover(highContrast)
        }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(
            LocalLensBackdrop provides rememberLensArtBackdrop(art),
            LocalContentColor provides colors.onSurface,
            content = content,
        )
    }
}

/** A card in the colors of the cover at [url], with the main button in plain white or black. */
@Composable
internal fun LensCoverCard(
    url: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val art = rememberLensArt(url)
    // The page colors of a television are clear, and this card paints its own.
    val scheme = MaterialTheme.colorScheme.run { if (surface.alpha < 1f) copy(surface = opaqueSurface) else this }
    val highContrast = Settings.shared.usesHighContrast
    val colors =
        remember(scheme, highContrast) {
            scheme.overCover(highContrast).let {
                it.copy(surfaceVariant = it.surfaceContainerHigh)
            }
        }
    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
            Box(modifier.clip(shape).lensArtBackground(art), content = content)
        }
    }
}
