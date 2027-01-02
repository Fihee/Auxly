package com.metrolist.shared.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import kotlin.math.min
import kotlin.math.roundToInt

/** The flying cover is in place here. The player's own cover then shows under it while it fades out. */
private const val LANDING_PROGRESS = 0.85f

/** The container has taken over from the mini player's glass here, while the two are still about the same size. */
internal const val GLASS_HANDOVER_PROGRESS = 0.05f

/** The flying cover is gone here. It lies over the title, so it must not linger. */
private const val LANDED_PROGRESS = 0.9f

/** Carries the cover from the mini player to its place in the full player and back, following the sheet. */
internal class PlayerCoverFlight {
    private class Anchor(
        val coordinates: LayoutCoordinates,
        val cornerRadius: Dp,
        val bounds: Rect?,
    ) {
        fun boundsIn(container: LayoutCoordinates): Rect? {
            if (!coordinates.isAttached) return null
            val own = bounds ?: Rect(Offset.Zero, coordinates.size.toSize())
            return Rect(container.localPositionOf(coordinates, own.topLeft), container.localPositionOf(coordinates, own.bottomRight))
        }
    }

    private var small: Anchor? = null
    private var large: Anchor? = null
    private val path = Path()

    /** How far the sheet is open. Read while drawing. */
    var progress: () -> Float = { 1f }

    /** The sharpest picture of the current cover that is loaded. */
    var picture: ImageBitmap? = null

    fun placeSmall(
        coordinates: LayoutCoordinates,
        cornerRadius: Dp,
    ) {
        small = Anchor(coordinates, cornerRadius, null)
    }

    fun placeLarge(
        coordinates: LayoutCoordinates,
        cornerRadius: Dp,
        bounds: Rect?,
    ) {
        large = Anchor(coordinates, cornerRadius, bounds)
    }

    private var flies: Boolean? = null

    /** Decided once as the sheet leaves its resting place, so that a cover which loads late never pops up on the way. */
    private fun canFly(open: Float): Boolean {
        if (open <= 0f || open >= 1f) {
            flies = null
            return false
        }
        val ready = picture != null && small?.coordinates?.isAttached == true && large?.coordinates?.isAttached == true
        return (flies ?: ready.also { flies = it }) && ready
    }

    /** Whether the player's own cover waits for the flying one, so that the cover never shows twice. */
    fun isFlying(): Boolean = progress().let { canFly(it) && it < LANDING_PROGRESS }

    fun hasLeft(): Boolean = canFly(progress())

    fun draw(
        scope: DrawScope,
        container: LayoutCoordinates?,
    ) {
        val open = progress()
        if (!canFly(open) || open >= LANDED_PROGRESS || container?.isAttached != true) return
        val image = picture ?: return
        val from = small ?: return
        val to = large ?: return
        val start = from.boundsIn(container) ?: return
        val travelled = (open / LANDING_PROGRESS).coerceAtMost(1f)
        val bounds = lerp(start, to.boundsIn(container) ?: return, travelled)
        val edge = min(image.width, image.height)
        with(scope) {
            path.rewind()
            path.addRoundRect(RoundRect(bounds, CornerRadius(lerp(from.cornerRadius.toPx(), to.cornerRadius.toPx(), travelled))))
            clipPath(path) {
                drawImage(
                    image = image,
                    srcOffset = IntOffset((image.width - edge) / 2, (image.height - edge) / 2),
                    srcSize = IntSize(edge, edge),
                    dstOffset = IntOffset(bounds.left.roundToInt(), bounds.top.roundToInt()),
                    dstSize = IntSize(bounds.width.roundToInt(), bounds.height.roundToInt()),
                    alpha = 1f - ((open - LANDING_PROGRESS) / (LANDED_PROGRESS - LANDING_PROGRESS)).coerceIn(0f, 1f),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }
}

/** Marks the mini player's cover, where the flight starts. It makes way for the flying one. */
@Composable
internal fun Modifier.miniPlayerCover(cornerRadius: Dp): Modifier {
    val flight = LocalPlayerArtworkHandoff.current?.flight ?: return this
    return onPlaced { flight.placeSmall(it, cornerRadius) }.drawWithContent { if (!flight.hasLeft()) drawContent() }
}

/** Hands the mini player's glass over to the growing container, whose edge would otherwise show beside that of the glass. */
@Composable
internal fun Modifier.fadesAsPlayerOpens(): Modifier {
    val flight = LocalPlayerArtworkHandoff.current?.flight ?: return this
    return graphicsLayer { alpha = (1f - flight.progress() / GLASS_HANDOVER_PROGRESS).coerceIn(0f, 1f) }
}

/** Marks the full player's cover, where the flight ends. Pass [bounds] when the cover is drawn into a larger element. */
@Composable
internal fun Modifier.fullPlayerCover(
    cornerRadius: Dp = 0.dp,
    bounds: Rect? = null,
): Modifier {
    val handoff = LocalPlayerArtworkHandoff.current ?: return this
    val artwork = LocalPlayerTrackArtwork.current
    val flight = handoff.flight
    SideEffect { if (artwork?.bitmap != null && artwork.url == handoff.url) flight.picture = artwork.bitmap }
    return onPlaced { flight.placeLarge(it, cornerRadius, bounds) }
}

/** Hides the full player's own cover until the flying one reaches it. */
@Composable
internal fun Modifier.hiddenDuringCoverFlight(): Modifier {
    val flight = LocalPlayerArtworkHandoff.current?.flight ?: return this
    return drawWithContent { if (!flight.isFlying()) drawContent() }
}
