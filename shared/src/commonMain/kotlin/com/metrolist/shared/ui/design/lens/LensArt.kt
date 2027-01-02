package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.metrolist.shared.ui.components.lyrics.lyricsContrastScrimAlpha
import com.metrolist.shared.ui.utils.configurePreparedArtwork
import com.metrolist.shared.ui.utils.pixelsToImageBitmap
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ART_SAMPLE_SIZE = 16
private const val ART_FADE_MILLIS = 700
private const val VIVID_SATURATION = 1.5f

/** Dark covers get this much light, so their colors still show through the shade. */
private const val MIN_BRIGHTNESS = 0.24f
private const val MAX_LIFT = 2.2f

/**
 * The colors of a cover, reduced to a few pixels and softened once. Stretching them over a page costs one small image per
 * frame, where a real blur of a full page would be computed again on every frame.
 */
@Stable
class LensArt internal constructor() {
    internal var previous by mutableStateOf<ImageBitmap?>(null)
    internal var current by mutableStateOf<ImageBitmap?>(null)
    internal val fade = Animatable(1f)

    /** Paints the colors over the whole draw area. Draws nothing until the cover has loaded. */
    internal fun DrawScope.drawArt(area: Size = size) {
        previous?.let { drawStretched(it, 1f, area) }
        current?.let { drawStretched(it, fade.value, area) }
    }
}

/** The colors of the playing cover, for the pages and the glass of the whole app. */
val LocalLensArt = compositionLocalOf<LensArt?> { null }

/** Loads the colors of [url] and fades from one cover to the next. */
@Composable
fun rememberLensArt(url: String?): LensArt {
    val context = LocalPlatformContext.current
    val art = remember { LensArt() }
    LaunchedEffect(context, url) {
        if (url == null) return@LaunchedEffect
        val next =
            withContext(Dispatchers.Default) {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(url)
                        .size(ART_SAMPLE_SIZE, ART_SAMPLE_SIZE)
                        .scale(Scale.FILL)
                        .precision(Precision.EXACT)
                        // Coil's keys ignore the size, and a cover shown elsewhere is far larger than this.
                        .memoryCacheKeyExtra("lens_art", ART_SAMPLE_SIZE.toString())
                        .configurePreparedArtwork()
                        .build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toImageBitmap()?.softened()
            } ?: return@LaunchedEffect
        art.previous = art.current
        art.fade.snapTo(0f)
        art.current = next
        art.fade.animateTo(1f, tween(ART_FADE_MILLIS))
        art.previous = null
    }
    return art
}

/** Still glass over the colors of a cover, by default the playing one. */
@Composable
internal fun rememberLensArtBackdrop(art: LensArt? = LocalLensArt.current): StillLensBackdrop {
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    return remember(art, surface) {
        StillLensBackdrop {
            drawRect(surface)
            art?.run { drawArt() }
        }
    }
}

/**
 * The background of a page: the surface color with the colors of a cover glowing through from the top.
 *
 * Every page draws its own, so pages stay opaque while they slide over each other. The colors keep their place in the
 * window, so a smaller page fits the one around it without a seam.
 */
@Composable
fun Modifier.lensArtBackground(art: LensArt? = LocalLensArt.current): Modifier {
    val surface = MaterialTheme.colorScheme.surface
    val shade = lensArtShade()
    var place by remember { mutableStateOf<Rect?>(null) }
    return onGloballyPositioned { coordinates ->
        place = Rect(-coordinates.positionInRoot(), coordinates.findRootCoordinates().size.toSize())
    }.drawBehind {
        val window = place ?: size.toRect()
        clipRect {
            translate(window.left, window.top) { drawLensArtBackground(art, surface, shade, window.size) }
        }
    }
}

/** The veil of the surface color that keeps text readable over the colors of a cover. */
@Composable
internal fun lensArtShade(): Brush {
    val surface = MaterialTheme.colorScheme.surface
    return remember(surface) {
        val dark = surface.luminance() < 0.5f
        Brush.verticalGradient(
            0f to surface.copy(alpha = if (dark) 0.3f else 0.55f),
            0.45f to surface.copy(alpha = if (dark) 0.62f else 0.74f),
            1f to surface.copy(alpha = if (dark) 0.84f else 0.86f),
        )
    }
}

/** Paints the background of a page of size [area], so a bar can repeat the part that lies under it. */
internal fun DrawScope.drawLensArtBackground(
    art: LensArt?,
    surface: Color,
    shade: Brush,
    area: Size,
) = drawInSize(area) {
    drawRect(surface)
    if (art?.current != null) {
        with(art) { drawArt() }
        drawRect(shade)
    }
}

/** A full-size background from the cover at [url], for a page or a dialog about one album, playlist or song. */
@Composable
fun LensArtBackground(
    url: String?,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.fillMaxSize().lensArtBackground(rememberLensArt(url)))
}

/**
 * The background of a wide player: the whole cover at [url] stretched over it, so the colors of its edges stay in view.
 *
 * It is darkened only as far as white text needs on the brightest spot.
 */
@Composable
fun LensPlayerBackground(
    url: String?,
    modifier: Modifier = Modifier,
) {
    val art = rememberLensArt(url)
    val scrim =
        remember(art.current) {
            art.current?.run {
                val pixels = IntArray(width * height).also { readPixels(it) }
                lyricsContrastScrimAlpha(Color.White, pixels.map(::Color))
            } ?: 0f
        }
    val animatedScrim by animateFloatAsState(scrim, tween(ART_FADE_MILLIS), label = "playerScrim")
    Spacer(
        modifier.fillMaxSize().drawBehind {
            drawRect(Color.Black)
            with(art) { drawArt() }
            drawRect(Color.Black, alpha = animatedScrim)
        },
    )
}

private fun DrawScope.drawStretched(
    image: ImageBitmap,
    alpha: Float,
    area: Size,
) = drawImage(
    image = image,
    dstSize = IntSize(area.width.toInt(), area.height.toInt()),
    alpha = alpha,
    filterQuality = FilterQuality.High,
)

/** The one color that stands for a reduced cover. */
internal fun ImageBitmap.averageColor(): Color {
    val pixels = IntArray(width * height).also { readPixels(it) }
    return Color(pixels.averaged(width, height, radius = maxOf(width, height))[0])
}

/** Blurs the few pixels of a reduced cover, so stretching them shows no squares. */
private fun ImageBitmap.softened(): ImageBitmap {
    val columns = width
    val rows = height
    var pixels = IntArray(columns * rows).also { readPixels(it) }
    repeat(3) { pixels = pixels.averaged(columns, rows, radius = 2) }
    return pixelsToImageBitmap(IntArray(pixels.size) { pixels[it].vivid() }, columns, rows)
}

private fun IntArray.averaged(
    columns: Int,
    rows: Int,
    radius: Int,
): IntArray =
    IntArray(size) { index ->
        val column = index % columns
        val row = index / columns
        var red = 0f
        var green = 0f
        var blue = 0f
        var count = 0
        for (y in (row - radius).coerceAtLeast(0)..(row + radius).coerceAtMost(rows - 1)) {
            for (x in (column - radius).coerceAtLeast(0)..(column + radius).coerceAtMost(columns - 1)) {
                val color = Color(this[y * columns + x])
                red += color.red
                green += color.green
                blue += color.blue
                count++
            }
        }
        val average = Color(red / count, green / count, blue / count)
        (0xFF shl 24) or ((average.red * 255).toInt() shl 16) or ((average.green * 255).toInt() shl 8) or (average.blue * 255).toInt()
    }

/** Still glass over the colors of the cover at [url]. */
@Composable
fun rememberLensArtBackdrop(url: String?): LensBackdrop = rememberLensArtBackdrop(rememberLensArt(url))

/** Averaging grays the colors of a cover, so this brings them back. Gray covers stay gray. */
private fun Int.vivid(): Int {
    val color = Color(this)
    val gray = color.red * 0.2126f + color.green * 0.7152f + color.blue * 0.0722f
    val lift = if (gray < MIN_BRIGHTNESS) MIN_BRIGHTNESS / gray.coerceAtLeast(0.02f) else 1f

    fun channel(value: Float): Int =
        (((gray + (value - gray) * VIVID_SATURATION) * lift.coerceAtMost(MAX_LIFT)).coerceIn(0f, 1f) * 255).toInt()
    return (0xFF shl 24) or (channel(color.red) shl 16) or (channel(color.green) shl 8) or channel(color.blue)
}
