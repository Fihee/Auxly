/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.WindowState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.utils.ComposeTrayManager

/** Minimizes the main window when the miniplayer opens, and lets only one of the two come back. */
@Composable
internal fun MiniplayerReplacesWindow(mainWindow: WindowState) {
    val isOpen = PlayerState.showMiniplayer
    var wasOpen by remember { mutableStateOf(isOpen) }
    var hasReplacedWindow by remember { mutableStateOf(false) }

    LaunchedEffect(isOpen) {
        if (isOpen == wasOpen) return@LaunchedEffect
        wasOpen = isOpen
        if (isOpen && ComposeTrayManager.windowVisible) {
            hasReplacedWindow = true
            mainWindow.isMinimized = true
        } else if (!isOpen) {
            hasReplacedWindow = false
            ComposeTrayManager.showWindow()
        }
    }
    LaunchedEffect(mainWindow.isMinimized) {
        if (!mainWindow.isMinimized && hasReplacedWindow) PlayerState.showMiniplayer = false
    }
}
