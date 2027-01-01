package com.metrolist.shared.karaoke

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.settings.Settings

/** Karaoke switch and voice level, read by every player's audio path. The switch lasts until the app closes. */
object Karaoke {
    var enabled by mutableStateOf(false)

    /** True while the voice at the playing position is not separated yet, so only the simpler filter lowers it. */
    var isPreparing by mutableStateOf(false)
        internal set

    /** How much of the singer stays while karaoke is on: 0 removes the voice, 1 leaves the song unchanged. */
    var vocalLevel: Float
        get() = Settings.shared.karaokeVocalLevel.coerceIn(0f, 1f)
        set(value) {
            Settings.shared.karaokeVocalLevel = value.coerceIn(0f, 1f)
        }

    val reduction: Float
        get() = if (enabled) 1f - vocalLevel else 0f
}
