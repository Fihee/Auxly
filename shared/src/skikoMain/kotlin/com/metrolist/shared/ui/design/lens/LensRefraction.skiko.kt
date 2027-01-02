package com.metrolist.shared.ui.design.lens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.impl.use

private val refraction by lazy { runCatching { RuntimeEffect.makeForShader(LENS_REFRACTION_SHADER) }.getOrNull() }

/** The part of the blur radius that Skia takes as the spread of its blur, as Compose converts it. */
private const val BLUR_RADIUS_TO_SIGMA = 0.57735f

internal actual class LensRefraction actual constructor() {
    private var key: List<Float>? = null
    private var filter: ImageFilter? = null
    private var effect: RenderEffect? = null

    actual fun effect(
        size: Size,
        cornerRadius: Float,
        blurRadius: Float,
        rimWidth: Float,
        bend: Float,
    ): RenderEffect {
        val next = listOf(size.width, size.height, cornerRadius, blurRadius, rimWidth, bend)
        effect?.takeIf { key == next }?.let { return it }
        close()
        key = next
        val shader = refraction ?: return BlurEffect(blurRadius, blurRadius, TileMode.Clamp).also { effect = it }
        val sigma = blurRadius * BLUR_RADIUS_TO_SIGMA + 0.5f
        val built =
            ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP).use { blur ->
                RuntimeShaderBuilder(shader).use { builder ->
                    builder.uniform("size", size.width, size.height)
                    builder.uniform("radius", cornerRadius)
                    builder.uniform("rim", rimWidth)
                    builder.uniform("bend", bend)
                    ImageFilter.makeRuntimeShader(builder, arrayOf("content"), arrayOf(blur))
                }
            }
        filter = built
        return built.asComposeRenderEffect().also { effect = it }
    }

    actual fun close() {
        key = null
        effect = null
        filter?.close()
        filter = null
    }
}
