package com.metrolist.shared.ui.utils

import androidx.compose.ui.Modifier

/** Keeps drags that start at the edge of the screen from going back on Android. */
internal expect fun Modifier.excludeBackGesture(): Modifier
