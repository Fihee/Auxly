package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.toSize
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.theme.LensMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** The lighter drop behind the chosen tab or chip. It lifts off the glass, slides over and settles again. */
@Stable
class LensHighlight<T> internal constructor(
    private val lifts: Boolean,
) {
    private var container: LayoutCoordinates? = null
    private val items = mutableStateMapOf<T, Rect>()
    private val place = Animatable(Rect.Zero, Rect.VectorConverter)
    private val lift = Animatable(0f)
    private var shown: T? = null

    internal fun place(coordinates: LayoutCoordinates) {
        container = coordinates
    }

    internal fun placeItem(
        key: T,
        coordinates: LayoutCoordinates,
    ) {
        val parent = container?.takeIf { it.isAttached } ?: return
        val bounds = Rect(parent.localPositionOf(coordinates, Offset.Zero), coordinates.size.toSize())
        if (items[key] != bounds) items[key] = bounds
    }

    internal fun removeItem(key: T) {
        items.remove(key)
    }

    internal suspend fun follow(selected: () -> T?) {
        snapshotFlow { selected()?.let { it to items[it] } }.collectLatest { target ->
            val bounds = target?.second
            if (bounds == null) {
                if (target == null) shown = null
                return@collectLatest
            }
            // A scrolled or resized row moves its highlight along without any motion of its own.
            val moves = shown != null && shown != target.first
            shown = target.first
            if (!moves && !place.isRunning) {
                place.snapTo(bounds)
                return@collectLatest
            }
            coroutineScope {
                val sliding = launch { place.animateTo(bounds, LensMotion.morph(Rect.VisibilityThreshold)) }
                if (lifts && !Settings.shared.usesCompatibilityMode) launch { lift.animateTo(1f, LensMotion.follow()) }
                sliding.join()
            }
        }
    }

    internal suspend fun settle() {
        snapshotFlow { place.isRunning && place.hasFarToGo() }.collectLatest { moving ->
            if (!moving && lift.value != 0f) lift.animateTo(0f, LensMotion.morph())
        }
    }

    private fun Animatable<Rect, *>.hasFarToGo(): Boolean =
        (targetValue.center - value.center).getDistance() > value.width * SETTLE_DISTANCE

    internal val isVisible: Boolean get() = !place.value.isEmpty

    /** The drop's place, larger while it is lifted. */
    internal fun bounds(): Rect {
        val rest = place.value
        val width = rest.width * LIFTED_WIDTH * lift.value / 2
        val height = rest.height * LIFTED_HEIGHT * lift.value / 2
        return Rect(rest.left - width, rest.top - height, rest.right + width, rest.bottom + height)
    }

    private companion object {
        // Measured on Apple's own segmented control, whose lifted drop is 1.17 times as wide and 1.4 times as high.
        const val LIFTED_WIDTH = 0.17f
        const val LIFTED_HEIGHT = 0.4f
        const val SETTLE_DISTANCE = 0.2f
    }
}

/** A list that fills its glass from side to side leaves no room for [lifts]. */
@Composable
fun <T> rememberLensHighlight(
    lifts: Boolean = true,
    selected: () -> T?,
): LensHighlight<T> {
    val highlight = remember { LensHighlight<T>(lifts) }
    LaunchedEffect(highlight) {
        launch { highlight.follow(selected) }
        highlight.settle()
    }
    return highlight
}

/** Draws the highlight behind a row of items. Do not clip the row tighter than the glass, or the lifted drop is cut off. */
fun <T> Modifier.lensHighlight(
    highlight: LensHighlight<T>,
    color: Color,
    corner: Dp = Dp.Unspecified,
): Modifier =
    onPlaced(highlight::place).drawBehind {
        if (!highlight.isVisible) return@drawBehind
        val bounds = highlight.bounds()
        drawRoundRect(
            color,
            bounds.topLeft,
            Size(bounds.width, bounds.height),
            CornerRadius(
                if (corner.isSpecified) {
                    corner.toPx()
                } else {
                    bounds.height /
                        2
                },
            ),
        )
    }

/** Marks one item of the row, by the same key that `selected` returns. */
@Composable
fun <T> Modifier.lensHighlightItem(
    highlight: LensHighlight<T>,
    key: T,
): Modifier {
    DisposableEffect(highlight, key) { onDispose { highlight.removeItem(key) } }
    return onPlaced { highlight.placeItem(key, it) }
}
