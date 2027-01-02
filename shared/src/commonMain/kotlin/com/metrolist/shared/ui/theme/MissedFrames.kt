package com.metrolist.shared.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.metrolist.shared.settings.CompatibilityMode
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.collectLatest

/**
 * Counts missed frames while [moving], so Automatic compatibility mode can turn on for a device that cannot keep up.
 * It only listens to frames the movement draws anyway and does nothing at rest.
 */
@Composable
internal fun MissedFramesEffect(moving: () -> Boolean) {
    val current = rememberUpdatedState(moving)
    LaunchedEffect(Unit) {
        snapshotFlow { current.value() }.collectLatest { if (it) MissedFrames.watch() }
    }
}

private object MissedFrames {
    /** Half of the frames being slower than this means that the movement ran below 40 frames a second. */
    private const val SLOW_FRAME_NANOS = 25_000_000L
    private const val FEWEST_FRAMES = 6

    /** The first movements after the start also pay for loading code, which says nothing about later ones. */
    private const val WARM_UP_MOVEMENTS = 3
    private const val SLOW_MOVEMENTS = 4
    private const val RECENT_MOVEMENTS = 6

    private var warmUp = WARM_UP_MOVEMENTS
    private val recent = ArrayDeque<Boolean>()

    suspend fun watch() {
        val settings = Settings.shared
        if (settings.compatibilityMode != CompatibilityMode.AUTOMATIC || settings.usesCompatibilityMode) return
        val frames = mutableListOf<Long>()
        try {
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                frames += now - last
                last = now
            }
        } finally {
            judge(frames)
        }
    }

    private fun judge(frames: MutableList<Long>) {
        if (frames.size < FEWEST_FRAMES) return
        if (warmUp > 0) {
            warmUp--
            return
        }
        frames.sort()
        recent += frames[frames.size / 2] > SLOW_FRAME_NANOS
        if (recent.size > RECENT_MOVEMENTS) recent.removeFirst()
        if (recent.count { it } >= SLOW_MOVEMENTS) {
            recent.clear()
            Settings.shared.rememberMissedFrames()
        }
    }
}
