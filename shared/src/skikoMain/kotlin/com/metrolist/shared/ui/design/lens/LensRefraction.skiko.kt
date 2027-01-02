package com.metrolist.shared.ui.design.lens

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
    private var key: LensOptics? = null
    private var filter: ImageFilter? = null
    private var effect: RenderEffect? = null

    actual val lights: Boolean get() = refraction != null

    actual fun effect(optics: LensOptics): RenderEffect {
        effect?.takeIf { key == optics }?.let { return it }
        close()
        key = optics
        val shader = refraction ?: return BlurEffect(optics.blurRadius, optics.blurRadius, TileMode.Clamp).also { effect = it }
        val sigma = optics.blurRadius * BLUR_RADIUS_TO_SIGMA + 0.5f
        val built =
            ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP).use { blur ->
                RuntimeShaderBuilder(shader).use { builder ->
                    optics.uniforms { name, values ->
                        when (values.size) {
                            1 -> builder.uniform(name, values[0])
                            2 -> builder.uniform(name, values[0], values[1])
                            else -> builder.uniform(name, values[0], values[1], values[2], values[3])
                        }
                    }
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
