package com.metrolist.shared.ui.design.lens

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import android.graphics.RenderEffect as AndroidRenderEffect

internal actual class LensRefraction actual constructor() {
    private var key: List<Float>? = null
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
        key = next
        // Android 12 blurs but has no shaders of its own, so the rim stays straight there.
        val built =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                runCatching {
                    val shader =
                        RuntimeShader(LENS_REFRACTION_SHADER).apply {
                            setFloatUniform("size", size.width, size.height)
                            setFloatUniform("radius", cornerRadius)
                            setFloatUniform("rim", rimWidth)
                            setFloatUniform("bend", bend)
                        }
                    AndroidRenderEffect
                        .createChainEffect(
                            AndroidRenderEffect.createRuntimeShaderEffect(shader, "content"),
                            AndroidRenderEffect.createBlurEffect(blurRadius, blurRadius, Shader.TileMode.CLAMP),
                        ).asComposeRenderEffect()
                }.getOrNull()
            } else {
                null
            }
        return (built ?: BlurEffect(blurRadius, blurRadius, TileMode.Clamp)).also { effect = it }
    }

    actual fun close() {
        key = null
        effect = null
    }
}
