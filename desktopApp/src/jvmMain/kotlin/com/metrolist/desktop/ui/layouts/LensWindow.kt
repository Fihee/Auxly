/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.ui.components.DesktopPlayerVisibility
import com.metrolist.desktop.ui.components.DesktopTitleBarHeight
import com.metrolist.desktop.ui.components.LensBottomPlayer
import com.metrolist.desktop.ui.components.LensBottomPlayerHeight
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.PlayerControlColors
import com.metrolist.shared.ui.design.lens.LensBackdropSource
import com.metrolist.shared.ui.design.lens.LocalLensArt
import com.metrolist.shared.ui.design.lens.LocalLensBackdrop
import com.metrolist.shared.ui.design.lens.rememberLensArt
import com.metrolist.shared.ui.design.lens.rememberLensBackdrop
import com.metrolist.shared.ui.design.lens.rememberLensStillBackdrop
import com.metrolist.shared.utils.OsUtil

/** The height at the foot of every page that the floating player bar covers. */
val LocalFloatingPlayerInset = compositionLocalOf { 0.dp }

/**
 * The window of the Lens look: plain pages, with the sidebar and the player bar floating on them.
 * [titleBar] stays beside the sidebar, so the sidebar reaches the top of the window.
 */
@Composable
internal fun LensWindow(
    sidebar: (@Composable (Modifier) -> Unit)?,
    tabBar: (@Composable () -> Unit)?,
    showPlayer: Boolean,
    playerAtTop: Boolean,
    toggleWindowFullscreen: () -> Unit,
    titleBar: @Composable () -> Unit,
    pages: @Composable ColumnScope.() -> Unit,
) {
    val art = rememberLensArt(PlayerState.currentArtworkUrl)
    // Plain colors behind the glass keep text readable over every cover. Only the full player takes the colors of the cover.
    val backdrop = rememberLensBackdrop(art = null)
    val surface = MaterialTheme.colorScheme.surface
    val showFloatingPlayer = showPlayer && !playerAtTop
    val inset = (if (showFloatingPlayer) LensBottomPlayerHeight else 0.dp) + (if (tabBar != null) TabBarHeight else 0.dp)
    CompositionLocalProvider(
        LocalLensArt provides art,
        // Nothing moves behind the sidebar and the title bar, so their glass needs no live picture of the page.
        LocalLensBackdrop provides rememberLensStillBackdrop(surface) { drawRect(surface) },
        LocalFloatingPlayerInset provides inset,
    ) {
        Row(Modifier.fillMaxSize().background(surface)) {
            sidebar?.invoke(Modifier.padding(start = WindowMargin, top = sidebarTopMargin(), bottom = WindowMargin))
            Column(Modifier.weight(1f).fillMaxHeight()) {
                titleBar()
                if (showPlayer && playerAtTop) WindowPlayer(toggleWindowFullscreen)
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LensBackdropSource(Modifier.fillMaxSize(), backdrop) {
                        Column(Modifier.fillMaxSize(), content = pages)
                    }
                    CompositionLocalProvider(LocalLensBackdrop provides backdrop) {
                        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (showFloatingPlayer) WindowPlayer(toggleWindowFullscreen)
                            tabBar?.invoke()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WindowPlayer(toggleWindowFullscreen: () -> Unit) {
    DesktopPlayerVisibility(visible = !PlayerState.isExpanded) {
        PlayerControlColors { LensBottomPlayer(toggleWindowFullscreen) }
    }
}

/** The shared tab bar with its margins. */
private val TabBarHeight = 84.dp
private val WindowMargin = 8.dp

/** macOS draws its window buttons over the corner that the sidebar would reach. */
@Composable
private fun sidebarTopMargin(): Dp = if (OsUtil.isMac && !Settings.shared.enableSystemWindowFrame) DesktopTitleBarHeight else WindowMargin
