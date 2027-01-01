package com.metrolist.shared.youtube.playback

import android.content.Context

object AndroidContextProvider {
    lateinit var applicationContext: Context

    /** Assigned together with [applicationContext], because the settings have other defaults on TVs. */
    var isTv: Boolean = false
}
