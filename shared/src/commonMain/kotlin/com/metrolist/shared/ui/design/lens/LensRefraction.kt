package com.metrolist.shared.ui.design.lens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RenderEffect

/** Builds the blur and the bent rim, and keeps them while the glass keeps its size. */
internal expect class LensRefraction() {
    fun effect(
        size: Size,
        cornerRadius: Float,
        blurRadius: Float,
        rimWidth: Float,
        bend: Float,
    ): RenderEffect

    fun close()
}

/**
 * Bends what lies behind the rim toward the middle, the way a thick edge of glass does, and brings its colors out.
 * Runs as AGSL on Android and as SkSL elsewhere.
 */
internal const val LENS_REFRACTION_SHADER = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float rim;
uniform float bend;

float edge(float2 p) {
    float2 q = abs(p - size * 0.5) - size * 0.5 + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 p) {
    float inside = -edge(p);
    float near = clamp(1.0 - inside / rim, 0.0, 1.0);
    float2 at = p;
    if (near > 0.0) {
        float2 slope = float2(
            edge(p + float2(1.0, 0.0)) - edge(p - float2(1.0, 0.0)),
            edge(p + float2(0.0, 1.0)) - edge(p - float2(0.0, 1.0)));
        float2 outward = slope / max(length(slope), 0.001);
        at = p - outward * (1.0 - sqrt(1.0 - near * near)) * bend;
    }
    half4 color = content.eval(clamp(at, float2(0.5), size - 0.5));
    half gray = dot(color.rgb, half3(0.2126, 0.7152, 0.0722));
    color.rgb = clamp(mix(half3(gray), color.rgb, 1.45), 0.0, color.a);
    return color;
}
"""
