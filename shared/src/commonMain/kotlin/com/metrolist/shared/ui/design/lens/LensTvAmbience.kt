package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.size.Scale
import com.metrolist.shared.ui.utils.configurePreparedArtwork
import com.metrolist.shared.ui.utils.pixelsToImageBitmap
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

/** The cover that colors the television screens behind the pages, and the glass above them. */
@Stable
class LensTvAmbience {
    var focusedArtwork by mutableStateOf<String?>(null)

    /** The cover of the album, playlist or artist whose page is open. */
    var pageArtwork by mutableStateOf<String?>(null)

    private var previous by mutableStateOf<ImageBitmap?>(null)
    private var current by mutableStateOf<ImageBitmap?>(null)
    private var screen by mutableStateOf(IntSize.Zero)
    private val fade = Animatable(1f)

    internal suspend fun show(image: ImageBitmap) {
        previous = current
        current = image
        fade.snapTo(0f)
        fade.animateTo(1f, tween(FADE_MILLIS))
        previous = null
    }

    internal fun measured(size: IntSize) {
        screen = size
    }

    /**
     * Draws the part of the screen's colors that lies behind an element at [origin] on the screen.
     *
     * Glass lets more light through than the page, by drawing with a lower [shade].
     */
    internal fun DrawScope.drawAmbience(
        base: Color,
        shade: Float,
        origin: Offset = Offset.Zero,
    ) {
        drawRect(base)
        val latest = current ?: return
        if (screen == IntSize.Zero) return
        translate(-origin.x, -origin.y) {
            previous?.let { drawCover(it, 1f) }
            drawCover(latest, if (previous == null) 1f else fade.value)
            val area = screen.toSize()
            drawRect(
                Brush.horizontalGradient(
                    0f to base.copy(alpha = (shade + 0.16f).coerceAtMost(1f)),
                    0.35f to base.copy(alpha = shade),
                    1f to base.copy(alpha = shade),
                    endX = area.width,
                ),
                size = area,
            )
            drawRect(
                Brush.verticalGradient(
                    0.45f to base.copy(alpha = 0f),
                    1f to base.copy(alpha = shade),
                    endY = area.height,
                ),
                size = area,
            )
        }
    }

    private fun DrawScope.drawCover(
        image: ImageBitmap,
        alpha: Float,
    ) = drawImage(image = image, dstSize = screen, alpha = alpha, filterQuality = FilterQuality.High)
}

val LocalLensTvAmbience = staticCompositionLocalOf<LensTvAmbience?> { null }

/** Colors the television screen from the picture at [url] while a page about it is open. */
@Composable
internal fun LensTvPageArtwork(url: String?) {
    val ambience = LocalLensTvAmbience.current ?: return
    DisposableEffect(ambience, url) {
        if (url != null) ambience.pageArtwork = url
        onDispose { if (ambience.pageArtwork == url) ambience.pageArtwork = null }
    }
}

/** How much of the page color covers the cover's colors. */
internal fun ambienceShade(dark: Boolean): Float = if (dark) 0.6f else 0.74f

private const val SAMPLE_SIZE = 16
private const val FADE_MILLIS = 700

/**
 * The colors of a cover, spread over the whole screen.
 *
 * The cover is reduced to a few pixels and softened once. Stretching that costs one image per frame, while a real blur of
 * a full television picture is too slow for streaming sticks.
 */
@Composable
fun LensTvAmbientBackground(
    artworkUrl: String?,
    modifier: Modifier = Modifier,
) {
    val ambience = LocalLensTvAmbience.current ?: return
    val context = LocalPlatformContext.current
    val surface = MaterialTheme.colorScheme.surface
    LaunchedEffect(context, artworkUrl) {
        if (artworkUrl == null) return@LaunchedEffect
        // Covers the remote only passes over do not change the colors.
        delay(350.milliseconds)
        val image =
            withContext(Dispatchers.Default) {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(artworkUrl)
                        .size(SAMPLE_SIZE, SAMPLE_SIZE)
                        .scale(Scale.FILL)
                        .configurePreparedArtwork()
                        .build()
                (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toImageBitmap()?.softened()
            } ?: return@LaunchedEffect
        ambience.show(image)
    }
    Spacer(
        modifier.fillMaxSize().onSizeChanged(ambience::measured).drawBehind {
            with(ambience) { drawAmbience(surface.copy(alpha = 1f), ambienceShade(surface.luminance() < 0.5f)) }
        },
    )
}

/** Blurs the few pixels of a reduced cover, so stretching them shows no squares. */
private fun ImageBitmap.softened(): ImageBitmap {
    val columns = width
    val rows = height
    var pixels = IntArray(columns * rows).also { readPixels(it) }
    repeat(3) { pixels = pixels.averaged(columns, rows, radius = 2) }
    return pixelsToImageBitmap(pixels, columns, rows)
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
