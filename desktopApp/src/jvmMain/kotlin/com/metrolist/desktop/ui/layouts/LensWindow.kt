/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.metrolist.shared.ui.design.lens.LensArtBackground
import com.metrolist.shared.ui.design.lens.LocalLensBackdrop
import com.metrolist.shared.ui.design.lens.rememberLensArtBackdrop
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.utils.OsUtil

/** The height at the foot of every page that the floating player bar covers. */
val LocalFloatingPlayerInset = compositionLocalOf { 0.dp }

/**
 * The window of the Lens look: the colors of the playing song fill it, and the sidebar and the player bar float on them.
 * [titleBar] stays beside the sidebar, so the sidebar reaches the top of the window.
 */
@Composable
internal fun LensWindow(
    route: Screen,
    compactSidebar: Boolean,
    showPlayer: Boolean,
    onNavigate: (String) -> Unit,
    toggleWindowFullscreen: () -> Unit,
    titleBar: @Composable () -> Unit,
    topBar: (@Composable () -> Unit)?,
    pages: @Composable ColumnScope.() -> Unit,
) {
    val coverUrl = PlayerState.currentArtworkUrl
    CompositionLocalProvider(
        LocalLensBackdrop provides rememberLensArtBackdrop(coverUrl),
        LocalFloatingPlayerInset provides if (showPlayer) LensBottomPlayerHeight else 0.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            LensArtBackground(coverUrl, Modifier.fillMaxSize())
            Column(Modifier.fillMaxSize()) {
                topBar?.invoke()
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    LensSidebar(
                        route = route,
                        onNavigate = onNavigate,
                        modifier = Modifier.padding(start = WindowMargin, top = sidebarTopMargin(topBar != null), bottom = WindowMargin),
                        compact = compactSidebar,
                    )
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        titleBar()
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            Column(Modifier.fillMaxSize(), content = pages)
                            if (showPlayer) FloatingPlayer(toggleWindowFullscreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.FloatingPlayer(toggleWindowFullscreen: () -> Unit) {
    Box(Modifier.align(Alignment.BottomCenter)) {
        DesktopPlayerVisibility(visible = !PlayerState.isExpanded) {
            PlayerControlColors { LensBottomPlayer(toggleWindowFullscreen) }
        }
    }
}

private val WindowMargin = 8.dp

/** macOS draws its window buttons over the corner that the sidebar would reach. */
@Composable
private fun sidebarTopMargin(belowTopBar: Boolean): Dp =
    when {
        belowTopBar -> 0.dp
        OsUtil.isMac && !Settings.shared.enableSystemWindowFrame -> DesktopTitleBarHeight
        else -> WindowMargin
    }
