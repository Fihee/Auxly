/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.Url

/** Recognizes the link in an Apple Music SharePlay code, such as `https://music.apple.com/join?p=…`. */
fun isAppleMusicJamLink(link: String): Boolean {
    if (!link.startsWith("https://", ignoreCase = true)) return false
    val url = runCatching { Url(link) }.getOrNull() ?: return false
    if (!url.host.equals("music.apple.com", ignoreCase = true) || url.port != 443 || url.user != null || url.password != null) return false
    // A storefront can precede the path, as in /us/join.
    val path = url.rawSegments.filter(String::isNotEmpty)
    return path.size in 1..2 && path.last() == "join" && !url.parameters["p"].isNullOrEmpty()
}

/** Opens Apple's web page for a jam from anywhere in the app. */
object AppleMusicJamWindow {
    var link by mutableStateOf<String?>(null)
        private set

    /** Returns whether [value] is an Apple Music jam link. */
    fun offer(value: String?): Boolean {
        link = value?.trim()?.takeIf(::isAppleMusicJamLink) ?: return false
        return true
    }

    fun close() {
        link = null
    }
}
