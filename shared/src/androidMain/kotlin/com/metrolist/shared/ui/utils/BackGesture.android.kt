package com.metrolist.shared.ui.utils

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

// Reaches past the margin beside the bars, where a drag that misses the end of a bar starts.
private val EdgeReach = 32.dp

@Composable
internal actual fun Modifier.excludeBackGesture(): Modifier {
    val reach = with(LocalDensity.current) { EdgeReach.toPx() }
    return systemGestureExclusion { coordinates ->
        Rect(-reach, 0f, coordinates.size.width + reach, coordinates.size.height.toFloat())
    }
}
