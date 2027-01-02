package com.metrolist.shared.ui.utils

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Keeps drags that start at the edge of the screen from going back on Android. */
@Composable
internal expect fun Modifier.excludeBackGesture(): Modifier
