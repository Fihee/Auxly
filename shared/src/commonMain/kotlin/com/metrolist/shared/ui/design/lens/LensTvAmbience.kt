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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.IntSize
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

/** The cover that colors the television screens behind the pages. */
@Stable
class LensTvAmbience {
    var focusedArtwork by mutableStateOf<String?>(null)
}

val LocalLensTvAmbience = staticCompositionLocalOf<LensTvAmbience?> { null }

private const val SAMPLE_SIZE = 16
private const val FADE_MILLIS = 700

/**
 * The colors of a cover, spread over the whole screen.
 *
 * The cover is reduced to a few pixels and softened once. Stretching that costs one image per frame, while a real blur of
 * a full television picture is too slow for streaming sticks. Pages with their own background hide it with [visible],
 * so the side menu has the color of the page beside it.
 */
@Composable
fun LensTvAmbientBackground(
    artworkUrl: String?,
    visible: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalPlatformContext.current
    val surface = MaterialTheme.colorScheme.surface
    val dark = surface.luminance() < 0.5f
    var previous by remember { mutableStateOf<ImageBitmap?>(null) }
    var current by remember { mutableStateOf<ImageBitmap?>(null) }
    val fade = remember { Animatable(1f) }
    val strength by animateFloatAsState(if (visible) 1f else 0f, tween(FADE_MILLIS / 2))
    LaunchedEffect(context, artworkUrl) {
        if (artworkUrl == null) return@LaunchedEffect
        // Covers the remote only passes over do not change the colors.
        delay(350.milliseconds)
        val next =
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
        previous = current
        current = next
        fade.snapTo(0f)
        fade.animateTo(1f, tween(FADE_MILLIS))
        previous = null
    }
    Spacer(
        modifier.fillMaxSize().drawWithCache {
            val shade =
                Brush.horizontalGradient(
                    0f to surface.copy(alpha = if (dark) 0.78f else 0.86f),
                    0.35f to surface.copy(alpha = if (dark) 0.62f else 0.76f),
                    1f to surface.copy(alpha = if (dark) 0.6f else 0.74f),
                )
            val floor = Brush.verticalGradient(0.45f to surface.copy(alpha = 0f), 1f to surface.copy(alpha = 0.6f))
            onDrawBehind {
                drawRect(surface)
                if (strength == 0f) return@onDrawBehind
                previous?.let { drawAmbient(it, 1f) }
                current?.let { drawAmbient(it, if (previous == null && fade.value == 1f) 1f else fade.value) }
                if (current != null) {
                    drawRect(shade)
                    drawRect(floor)
                    if (strength < 1f) drawRect(surface, alpha = 1f - strength)
                }
            }
        },
    )
}

private fun DrawScope.drawAmbient(
    image: ImageBitmap,
    alpha: Float,
) = drawImage(
    image = image,
    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
    alpha = alpha,
    filterQuality = FilterQuality.High,
)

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
