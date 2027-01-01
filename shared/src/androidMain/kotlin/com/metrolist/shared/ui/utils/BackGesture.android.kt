package com.metrolist.shared.ui.utils

import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.ui.Modifier

internal actual fun Modifier.excludeBackGesture(): Modifier = systemGestureExclusion()
