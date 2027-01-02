package com.metrolist.shared.ui.design.lens

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect

/** What decides how one piece of glass bends and lights what lies behind it. Lengths are in pixels. */
internal data class LensOptics(
    val size: Size,
    val cornerRadius: Float,
    val blurRadius: Float,
    val rimWidth: Float,
    val bend: Float,
    val edgeWidth: Float,
    val fill: Color,
    val dark: Boolean,
) {
    /** The numbers of [LENS_REFRACTION_SHADER]. */
    fun uniforms(set: (String, FloatArray) -> Unit) {
        set("size", floatArrayOf(size.width, size.height))
        set("radius", floatArrayOf(cornerRadius))
        set("rim", floatArrayOf(rimWidth))
        set("bend", floatArrayOf(bend))
        set("edgeWidth", floatArrayOf(edgeWidth))
        set("fill", floatArrayOf(fill.red, fill.green, fill.blue, fill.alpha))
        set("dark", floatArrayOf(if (dark) 1f else 0f))
    }
}

/** Builds the blur and the bent, lit rim, and keeps them while the glass keeps its size and colors. */
internal expect class LensRefraction() {
    /** Whether [effect] also paints the tint and the light on the edge. Without shaders it only blurs. */
    val lights: Boolean

    fun effect(optics: LensOptics): RenderEffect

    fun close()
}

/**
 * The glass itself. The rim shows what lies deeper inside, mirrored and squeezed, the way a thick rounded edge does. Busy
 * and bright content is evened out a little so text on the glass stays readable. The edge catches light from the upper left
 * and lets it out at the lower right, in the colors that lie behind it, next to a thin dark line.
 *
 * Runs as AGSL on Android and as SkSL elsewhere.
 */
internal const val LENS_REFRACTION_SHADER = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float rim;
uniform float bend;
uniform float edgeWidth;
uniform float4 fill;
uniform float dark;

float edge(float2 p) {
    float2 q = abs(p - size * 0.5) - size * 0.5 + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

half4 main(float2 p) {
    float inside = -edge(p);
    float2 slope = float2(
        edge(p + float2(1.0, 0.0)) - edge(p - float2(1.0, 0.0)),
        edge(p + float2(0.0, 1.0)) - edge(p - float2(0.0, 1.0)));
    float2 outward = slope / max(length(slope), 0.001);
    float near = clamp(1.0 - inside / rim, 0.0, 1.0);
    float curve = 1.0 - sqrt(max(1.0 - near * near, 0.0));
    float2 at = clamp(p - outward * curve * bend, float2(0.5), size - 0.5);
    // Edges split light a little, which shows as a faint color fringe.
    float2 split = outward * curve * bend * 0.07;
    half3 color = half3(
        content.eval(clamp(at - split, float2(0.5), size - 0.5)).r,
        content.eval(at).g,
        content.eval(clamp(at + split, float2(0.5), size - 0.5)).b);

    half gray = dot(color, half3(0.2126, 0.7152, 0.0722));
    half3 vivid = max(mix(half3(gray), color, 1.35), 0.0);
    vivid *= mix(1.0, 1.0 - 0.25 * smoothstep(0.35, 1.0, gray), half(dark));
    half3 glass = mix(vivid, half3(fill.rgb), half(fill.a));

    float facing = dot(outward, float2(-0.6, -0.8));
    float lit = facing > 0.0 ? facing : -0.75 * facing;
    lit = 0.22 + 0.78 * lit * lit;
    float line = 1.0 - smoothstep(edgeWidth * 0.8, edgeWidth * 1.9, abs(inside - edgeWidth * 1.1) + edgeWidth * 0.5);
    float glow = near * near * near * mix(0.16, 0.07, dark);
    half3 shine = min(vivid * 1.5 + mix(0.55, 0.34, half(dark)), 1.0);
    glass = mix(glass, shine, half(clamp(lit * (line * mix(0.95, 0.5, dark) + glow), 0.0, 1.0)));
    float rimShade = 1.0 - smoothstep(0.0, edgeWidth * 0.9, inside);
    glass *= half(1.0 - rimShade * mix(0.14, 0.4, dark));
    return half4(clamp(glass, 0.0, 1.0), 1.0);
}
"""
