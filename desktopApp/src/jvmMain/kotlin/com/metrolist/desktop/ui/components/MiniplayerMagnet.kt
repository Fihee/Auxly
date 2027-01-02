/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.MouseInfo
import java.awt.Point
import java.awt.Rectangle
import java.awt.Toolkit
import java.awt.Window
import kotlin.math.roundToInt

/** Pulls the miniplayer to a corner of its screen when it comes close, and keeps it there when its size changes. */
internal class MiniplayerMagnet(
    private val window: Window,
    private val scope: CoroutineScope,
) {
    private enum class Corner(
        val isRight: Boolean,
        val isBottom: Boolean,
    ) {
        TOP_LEFT(false, false),
        TOP_RIGHT(true, false),
        BOTTOM_LEFT(false, true),
        BOTTOM_RIGHT(true, true),
    }

    private var corner: Corner? = Corner.BOTTOM_RIGHT
    private var free = window.location
    private var area = workArea(window.graphicsConfiguration)

    /** How far the window has gone from where the pointer holds it to the corner. */
    private val pull = Animatable(1f)
    private var pullJob: Job? = null

    fun onDragStart() {
        free = window.location
    }

    fun onDrag(
        location: Point,
        pointer: Point,
    ) {
        free = location
        area = workArea(screenAt(pointer) ?: window.graphicsConfiguration)
        val near =
            Corner.entries.firstOrNull {
                val target = it.location(area)
                // A window pushed past the corner counts too.
                val beyondX = if (it.isRight) target.x - location.x else location.x - target.x
                val beyondY = if (it.isBottom) target.y - location.y else location.y - target.y
                beyondX <= REACH && beyondY <= REACH
            }
        if (near != null && near != corner) {
            corner = near
            animatePull(from = 0f, to = 1f)
        } else if (near == null && corner != null) {
            val last = corner
            corner = null
            animatePull(from = pull.value, to = 0f, towards = last)
        } else if (near == null && pullJob?.isActive != true) {
            window.location = location
        }
    }

    /** Puts the window back in its corner after its size changed. */
    fun onSizeChanged() {
        val docked = corner ?: return
        if (pullJob?.isActive == true) return
        area = workArea(window.graphicsConfiguration)
        window.location = docked.location(area)
    }

    private fun animatePull(
        from: Float,
        to: Float,
        towards: Corner? = corner,
    ) {
        pullJob?.cancel()
        pullJob =
            scope.launch {
                pull.snapTo(from)
                if (Settings.shared.reducesMotion) {
                    pull.snapTo(to)
                    move(towards)
                } else {
                    pull.animateTo(to, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium)) { move(towards) }
                }
            }
    }

    private fun move(towards: Corner?) {
        val target = towards?.location(area) ?: free
        window.setLocation(
            (free.x + (target.x - free.x) * pull.value).roundToInt(),
            (free.y + (target.y - free.y) * pull.value).roundToInt(),
        )
    }

    private fun Corner.location(area: Rectangle) =
        Point(
            if (isRight) area.x + area.width - window.width - GAP else area.x + GAP,
            if (isBottom) area.y + area.height - window.height - GAP else area.y + GAP,
        )

    private fun screenAt(point: Point): GraphicsConfiguration? =
        GraphicsEnvironment
            .getLocalGraphicsEnvironment()
            .screenDevices
            .map { it.defaultConfiguration }
            .firstOrNull { it.bounds.contains(point) }

    /** The screen without the taskbar. */
    private fun workArea(screen: GraphicsConfiguration): Rectangle {
        val insets = Toolkit.getDefaultToolkit().getScreenInsets(screen)
        val bounds = screen.bounds
        return Rectangle(
            bounds.x + insets.left,
            bounds.y + insets.top,
            bounds.width - insets.left - insets.right,
            bounds.height - insets.top - insets.bottom,
        )
    }

    private companion object {
        const val GAP = 12
        const val REACH = 56
    }
}

private const val FOLLOW_INTERVAL_MILLIS = 8L

/** Moves the miniplayer with the pointer and lets [magnet] catch it near a corner. */
@Composable
internal fun MiniplayerDragArea(
    window: Window,
    magnet: MiniplayerMagnet,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.pointerInput(window, magnet) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Final)
                    if (!currentEvent.buttons.isPrimaryPressed) continue
                    val start = MouseInfo.getPointerInfo()?.location ?: continue
                    val origin = window.location
                    var isDragging = false
                    while (true) {
                        // The window follows the pointer, so its position inside the window often stays and sends no event.
                        val event = withTimeoutOrNull(FOLLOW_INTERVAL_MILLIS) { awaitPointerEvent() }
                        if (event != null && !event.buttons.isPrimaryPressed) break
                        val pointer = MouseInfo.getPointerInfo()?.location ?: continue
                        val x = pointer.x - start.x
                        val y = pointer.y - start.y
                        if (!isDragging) {
                            if (x * x + y * y < 16) continue
                            isDragging = true
                            magnet.onDragStart()
                        }
                        magnet.onDrag(Point(origin.x + x, origin.y + y), pointer)
                    }
                }
            }
        },
    ) { content() }
}
