package com.metrolist.shared.karaoke.mic

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Opens the phone microphone window from anywhere in the app, including links and scanned codes. */
object PhoneMicWindow {
    var visible by mutableStateOf(false)
        private set

    /** A speaker's link that waits for the user to confirm using this phone's microphone. */
    var invite by mutableStateOf<String?>(null)
        private set

    fun open() {
        visible = true
    }

    /** Returns whether [link] is a phone microphone link. */
    fun offer(link: String?): Boolean {
        if (link == null || !isPhoneMicLink(link)) return false
        invite = link.trim()
        visible = true
        return true
    }

    fun clearInvite() {
        invite = null
    }

    fun close() {
        visible = false
        invite = null
    }
}
