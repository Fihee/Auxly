package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.traverseAncestors
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.theme.LensMotion
import kotlinx.coroutines.launch

/** How the element under the remote shows it. Each one also lifts toward the viewer. */
internal enum class LensTvFocus {
    /** A bright sheet of glass behind rows and cards, whose pictures keep their colors. */
    PLATE,

    /** Solid glass with dark text and icons, for controls without pictures. */
    SOLID,

    /** Light inside the shape, for a bar of glass that has no room around it. */
    FILL,

    /** A halo, for controls that are solid without the focus. */
    HALO,
}

private val LiftDistance = 6.dp
private const val MAX_LIFT = 1.08f

/** Rows wider than this lie next to each other or reach the edge of the screen, so they stay within their bounds. */
private val WideRow = 480.dp
private val WideLiftDistance = 2.dp

/** How far the sheet of glass reaches past a row or card, so nothing touches its edge. */
private val PlateReachX = 7.dp
private val PlateReachY = 5.dp

/**
 * Turns light text and icons dark, or the other way round, and lets the fill below them vanish. What is as bright as the
 * text keeps its opacity, and what is as dark as the page loses it.
 */
private fun inverted(
    ink: Color,
    content: Color,
): ColorFilter {
    val isLight = ink.luminance() > 0.5f
    val lightness = if (isLight) 3f else -1.15f
    // Counting the opacity twice also drops the faint layer that Material draws over a focused control.
    val opacity = if (isLight) 2f else 1f
    return ColorFilter.colorMatrix(
        ColorMatrix(
            floatArrayOf(
                *floatArrayOf(0f, 0f, 0f, 0f, content.red * 255f),
                *floatArrayOf(0f, 0f, 0f, 0f, content.green * 255f),
                *floatArrayOf(0f, 0f, 0f, 0f, content.blue * 255f),
                *floatArrayOf(0.3f * lightness, 0.59f * lightness, 0.11f * lightness, opacity, if (isLight) -3.5f * 255f else 0f),
            ),
        ),
    )
}

private val DarkContent = inverted(Color.White, Color(0xFF101116))
private val LightContent = inverted(Color.Black, Color.White)

internal fun Modifier.lensTvFocus(
    shape: Shape,
    ink: Color,
    style: LensTvFocus,
    focused: Boolean? = null,
): Modifier = then(LensTvFocusElement(shape, ink, style, focused))

private data class LensTvFocusElement(
    val shape: Shape,
    val ink: Color,
    val style: LensTvFocus,
    val focused: Boolean?,
) : ModifierNodeElement<LensTvFocusNode>() {
    override fun create() = LensTvFocusNode(shape, ink, style, focused)

    override fun update(node: LensTvFocusNode) {
        node.shape = shape
        node.ink = ink
        node.style = style
        node.forced = focused
        node.onFocusChange()
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "lensTvFocus"
    }
}

private object LensTvFocusKey

private class LensTvFocusNode(
    var shape: Shape,
    var ink: Color,
    var style: LensTvFocus,
    var forced: Boolean?,
) : Modifier.Node(),
    FocusEventModifierNode,
    DrawModifierNode,
    TraversableNode {
    override val traverseKey: Any get() = LensTvFocusKey

    private val lift = Animatable(0f)
    private var targetFocused = false

    val isShown: Boolean get() = forced ?: targetFocused

    override fun onAttach() = onFocusChange()

    override fun onFocusEvent(focusState: FocusState) {
        if (targetFocused == focusState.isFocused) return
        targetFocused = focusState.isFocused
        onFocusChange()
    }

    fun onFocusChange() = animateLift(lift, isShown)

    override fun ContentDrawScope.draw() = drawLifted(lift.value, shape, ink, style)
}

private fun Modifier.Node.animateLift(
    lift: Animatable<Float, *>,
    focused: Boolean,
) {
    val target = if (focused) 1f else 0f
    if (isAttached && lift.targetValue != target) coroutineScope.launch { lift.animateTo(target, LensMotion.focus()) }
}

private fun ContentDrawScope.drawLifted(
    lift: Float,
    shape: Shape,
    ink: Color,
    style: LensTvFocus,
) {
    if (lift <= 0.01f || size.minDimension <= 0f) {
        drawContent()
        return
    }
    if (style == LensTvFocus.FILL) {
        drawContent()
        drawOutline(shape.createOutline(size, layoutDirection, this), ink.copy(alpha = 0.2f * lift))
        drawGlassRim(shape, ink, 1.6f * lift)
        return
    }
    val isWide = size.width > WideRow.toPx()
    // Wide rows would reach over the edge of the screen if they grew as much as a button.
    val full = minOf(MAX_LIFT, 1f + 2f * (if (isWide) WideLiftDistance else LiftDistance).toPx() / size.maxDimension)
    scale(1f + (full - 1f) * lift) {
        val outline = shape.createOutline(size, layoutDirection, this)
        when (style) {
            LensTvFocus.PLATE -> {
                val reachX = if (isWide) 0f else PlateReachX.toPx()
                val reachY = if (isWide) 0f else PlateReachY.toPx()
                inset(-reachX, -reachY) {
                    drawOutline(shape.createOutline(size, layoutDirection, this), ink.copy(alpha = 0.2f * lift))
                    drawGlassRim(shape, ink, lift)
                }
                this@drawLifted.drawContent()
            }

            LensTvFocus.HALO -> {
                val reach = 4.dp.toPx()
                scale((size.width + 2 * reach) / size.width, (size.height + 2 * reach) / size.height) {
                    drawOutline(outline, ink.copy(alpha = 0.4f * lift))
                }
                this@drawLifted.drawContent()
            }

            LensTvFocus.SOLID -> {
                drawOutline(outline, ink.copy(alpha = ink.alpha * lift))
                if (lift < 0.5f) {
                    this@drawLifted.drawContent()
                } else {
                    drawIntoCanvas { canvas ->
                        canvas.saveLayer(
                            Rect(0f, 0f, size.width, size.height),
                            Paint().apply {
                                colorFilter =
                                    if (ink.luminance() > 0.5f) DarkContent else LightContent
                            },
                        )
                        this@drawLifted.drawContent()
                        canvas.restore()
                    }
                }
            }
        }
    }
}

/** The glass focus of everything clickable that does not choose its own shape. */
internal data class LensTvIndication(
    val ink: State<Color>,
) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = LensTvIndicationNode(interactionSource, ink)
}

private class LensTvIndicationNode(
    private val interactionSource: InteractionSource,
    private val ink: State<Color>,
) : Modifier.Node(),
    DrawModifierNode {
    private val focuses = mutableSetOf<FocusInteraction.Focus>()
    private val presses = mutableSetOf<PressInteraction.Press>()
    private val lift = Animatable(0f)
    private val shape = RoundedCornerShape(12.dp)

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focuses += interaction
                    is FocusInteraction.Unfocus -> focuses -= interaction.focus
                    is PressInteraction.Press -> presses += interaction
                    is PressInteraction.Release -> presses -= interaction.press
                    is PressInteraction.Cancel -> presses -= interaction.press
                }
                animateLift(lift, focuses.isNotEmpty())
                invalidateDraw()
            }
        }
    }

    override fun onDetach() {
        focuses.clear()
        presses.clear()
    }

    override fun ContentDrawScope.draw() {
        if (presses.isNotEmpty()) drawOutline(shape.createOutline(size, layoutDirection, this), ink.value.copy(alpha = 0.16f))
        if (hasOwnFocus()) drawContent() else drawLifted(lift.value, shape, ink.value, LensTvFocus.PLATE)
    }

    /** Whether the focused item already shows the focus in its own shape. */
    private fun hasOwnFocus(): Boolean {
        var found = false
        traverseAncestors(LensTvFocusKey) { node ->
            found = (node as LensTvFocusNode).isShown
            !found
        }
        return found
    }
}

/** The bright upper edge of a glass shape that fades toward the lower one. */
internal fun DrawScope.drawGlassRim(
    shape: Shape,
    ink: Color,
    strength: Float = 1f,
) {
    val width = 1.dp.toPx()
    if (size.minDimension <= width * 2) return
    inset(width / 2) {
        drawOutline(
            shape.createOutline(size, layoutDirection, this),
            Brush.verticalGradient(
                0f to ink.copy(alpha = 0.55f * strength),
                0.5f to ink.copy(alpha = 0.14f * strength),
                1f to ink.copy(alpha = 0.26f * strength),
            ),
            style = Stroke(width),
        )
    }
}
