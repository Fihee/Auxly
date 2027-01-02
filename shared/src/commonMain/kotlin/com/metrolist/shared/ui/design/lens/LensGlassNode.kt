package com.metrolist.shared.ui.design.lens

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.setOutline
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.unit.toSize

// Compared with Apple's iOS 27 pictures of Apple Music: text stays recognizable in the middle and mirrors at the rim.
internal val LensGlassBlur = 2.5.dp
internal val LensDarkGlassBlur = 1.2.dp
private val RimWidth = 15.dp
private val RimBend = 32.dp
private val EdgeWidth = 1.dp

/** How white the glass turns while a finger lights it up. */
private const val LIGHT_ALPHA = 0.3f

/** The colors of one piece of glass. */
internal data class LensGlassColors(
    val fill: Color,
    /** The color under the page, which shows where the content is transparent. */
    val page: Color,
    /** Stands in for the glass when there is no backdrop, so text on it stays readable. */
    val solidFill: Color,
    val solidEdge: Color,
    val dark: Boolean,
) {
    /** Light from the upper left that leaves the glass at the lower right, for glass without a shader. */
    val edge =
        Brush.linearGradient(
            0f to Color.White.copy(alpha = if (dark) 0.35f else 0.95f),
            0.35f to Color.White.copy(alpha = if (dark) 0.14f else 0.3f),
            0.65f to Color.White.copy(alpha = if (dark) 0.1f else 0.25f),
            1f to Color.White.copy(alpha = if (dark) 0.28f else 0.85f),
        )
}

internal data class LensGlassElement(
    val shape: Shape,
    val colors: LensGlassColors,
    val backdrop: LensBackdrop?,
    val blur: Dp,
    val light: () -> Float,
) : ModifierNodeElement<LensGlassNode>() {
    override fun create() = LensGlassNode(shape, colors, backdrop, blur, light)

    override fun update(node: LensGlassNode) {
        node.shape = shape
        node.colors = colors
        node.backdrop = backdrop
        node.blur = blur
        node.light = light
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "lensGlass"
        properties["shape"] = shape
    }
}

/**
 * Draws glass behind its content: the backdrop, bent and mirrored at the rim, under a thin tint, with light that follows the edge.
 *
 * It only reads the backdrop while drawing, so nothing is composed or measured again when content scrolls below it, and
 * nothing is drawn while everything stands still.
 */
internal class LensGlassNode(
    var shape: Shape,
    var colors: LensGlassColors,
    var backdrop: LensBackdrop?,
    var blur: Dp,
    var light: () -> Float,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var coordinates: LayoutCoordinates? = null
    private var position = Offset.Unspecified

    private var behind: GraphicsLayer? = null
    private var glass: GraphicsLayer? = null
    private val lens = LensRefraction()

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        val next = coordinates.positionInRoot()
        if (next != position) {
            position = next
            if (backdrop != null) invalidateDraw()
        }
    }

    override fun onDetach() {
        val context = requireGraphicsContext()
        behind?.let(context::releaseGraphicsLayer)
        glass?.let(context::releaseGraphicsLayer)
        behind = null
        glass = null
        coordinates = null
        lens.close()
    }

    override fun ContentDrawScope.draw() {
        val outline = shape.createOutline(size, layoutDirection, this)
        val source = backdrop.visible()
        if (source == null || size.minDimension < 1f) {
            drawOutline(outline, colors.solidFill)
            drawOutline(outline, colors.solidEdge, style = Stroke(0.5.dp.toPx()))
        } else {
            val surface = glass ?: requireGraphicsContext().createGraphicsLayer().also { glass = it }
            // A recording inside another one must not take its density from the scope that waits for it.
            val plain = Density(density, fontScale)
            surface.record(plain, layoutDirection, size.toIntSize()) {
                drawRect(colors.page)
                when (source) {
                    is LiveLensBackdrop -> drawLive(source, outline, plain)
                    is StillLensBackdrop -> drawStill(source)
                }
                if (source !is LiveLensBackdrop || !lens.lights) {
                    drawRect(colors.fill)
                    drawOutline(outline, colors.edge, style = Stroke(EdgeWidth.toPx() * 2))
                }
                val glow = light().coerceIn(0f, 1f)
                if (glow > 0f) drawRect(Color.White, alpha = glow * LIGHT_ALPHA)
            }
            surface.setOutline(outline)
            surface.clip = true
            drawLayer(surface)
        }
        drawContent()
    }

    // Glass beside the content shares its window. Glass of a menu or dialog lies in a window above it.
    // Read while drawing, so glass that is drawn before its page is placed updates.
    private fun LensBackdrop?.visible(): LensBackdrop? =
        if (this is LiveLensBackdrop && coordinates?.let(::reaches) != true) still else this

    private fun DrawScope.drawLive(
        source: LiveLensBackdrop,
        outline: Outline,
        plain: Density,
    ) {
        val content = source.content
        val from = content.coordinates?.takeIf { it.isAttached }
        val target = coordinates?.takeIf { it.isAttached }
        if (from == null || target == null) {
            drawRect(colors.solidFill)
            return
        }
        val corner = Offset(size.width, size.height)
        val origin =
            if (source.fromPopup) {
                from.screenToLocal(
                    target.localToScreen(Offset.Zero),
                )
            } else {
                from.localPositionOf(target, Offset.Zero)
            }
        val end = if (source.fromPopup) from.screenToLocal(target.localToScreen(corner)) else from.localPositionOf(target, corner)
        if (end.x <= origin.x || end.y <= origin.y) return
        val layer = behind ?: requireGraphicsContext().createGraphicsLayer().also { behind = it }
        layer.renderEffect =
            lens.effect(
                LensOptics(
                    size = size,
                    cornerRadius = outline.cornerRadius(),
                    blurRadius = blur.toPx(),
                    rimWidth = minOf(RimWidth.toPx(), size.minDimension / 3f),
                    bend = minOf(RimBend.toPx(), size.minDimension * 0.7f),
                    edgeWidth = EdgeWidth.toPx(),
                    fill = colors.fill,
                    dark = colors.dark,
                ),
            )
        layer.record(plain, layoutDirection, size.toIntSize()) {
            // A container that scales the glass, such as a pressed button, does not scale what lies behind it.
            scale(size.width / (end.x - origin.x), size.height / (end.y - origin.y), pivot = Offset.Zero) {
                translate(-origin.x, -origin.y) { drawLayer(content.content) }
            }
        }
        drawLayer(layer)
    }

    private fun DrawScope.drawStill(source: StillLensBackdrop) {
        val root = coordinates?.takeIf { it.isAttached }?.findRootCoordinates()
        val window = root?.size?.toSize() ?: size
        val at = if (position == Offset.Unspecified) Offset.Zero else position
        translate(-at.x, -at.y) {
            val block = source.draw
            drawInSize(window, block)
        }
    }
}

private fun LiveLensBackdrop.reaches(glass: LayoutCoordinates): Boolean {
    val page = content.coordinates?.takeIf { it.isAttached } ?: return false
    return glass.isAttached && (page.findRootCoordinates() === glass.findRootCoordinates()) != fromPopup
}

/** Draws [block] as if the area were as large as [size], such as the window around one piece of glass. */
internal fun DrawScope.drawInSize(
    size: Size,
    block: DrawScope.() -> Unit,
) {
    val previous = drawContext.size
    drawContext.size = size
    try {
        block()
    } finally {
        drawContext.size = previous
    }
}

private fun Outline.cornerRadius(): Float =
    when (this) {
        is Outline.Rounded -> minOf(roundRect.topLeftCornerRadius.x, roundRect.bottomLeftCornerRadius.x)
        else -> 0f
    }
