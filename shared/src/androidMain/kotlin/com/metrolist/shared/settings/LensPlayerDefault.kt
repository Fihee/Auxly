package com.metrolist.shared.settings

import com.metrolist.shared.youtube.playback.AndroidContextProvider

internal actual val usesLensPlayerByDefault: Boolean get() = !AndroidContextProvider.isTv
