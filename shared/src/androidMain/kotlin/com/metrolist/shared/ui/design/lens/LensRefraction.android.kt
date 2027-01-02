package com.metrolist.shared.ui.design.lens

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import android.graphics.RenderEffect as AndroidRenderEffect

internal actual class LensRefraction actual constructor() {
    private var key: LensOptics? = null
    private var effect: RenderEffect? = null

    actual val lights: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    actual fun effect(optics: LensOptics): RenderEffect {
        effect?.takeIf { key == optics }?.let { return it }
        key = optics
        val radius = optics.blurRadius
        // Android 12 blurs but has no shaders of its own, so the rim stays straight there.
        val built =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val shader = RuntimeShader(LENS_REFRACTION_SHADER).apply { optics.uniforms(::setFloatUniform) }
                AndroidRenderEffect
                    .createChainEffect(
                        AndroidRenderEffect.createRuntimeShaderEffect(shader, "content"),
                        AndroidRenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP),
                    ).asComposeRenderEffect()
            } else {
                BlurEffect(radius, radius, TileMode.Clamp)
            }
        return built.also { effect = it }
    }

    actual fun close() {
        key = null
        effect = null
    }
}
