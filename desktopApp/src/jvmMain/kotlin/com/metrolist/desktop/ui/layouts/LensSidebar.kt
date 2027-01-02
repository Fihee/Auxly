/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.desktop.state.content.BrowseState
import com.metrolist.desktop.state.content.LibraryState
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.new_label
import com.metrolist.shared.generated.resources.playlists
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.settings.NavigationId
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LensSidebarAccount
import com.metrolist.shared.ui.navigation.LensSidebarPane
import com.metrolist.shared.ui.navigation.LensSidebarRow
import com.metrolist.shared.ui.navigation.NEW_MUSIC_BROWSE_ID
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.navigation.lensSidebarLibrary
import com.metrolist.shared.ui.navigation.lensSidebarPlaylists
import com.metrolist.shared.ui.navigation.rememberSidebarPlaylists
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext

/** The sidebar of the Lens look: the pages, the parts of the library and every saved playlist. */
@Composable
internal fun LensSidebar(
    route: Screen,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    attached: Boolean = false,
) {
    val playlists = rememberSidebarPlaylists(remember { GlobalContext.get().get<MusicDatabase>() })
    val visibleIds = LibraryState.sidebarNavItems.filter { it.visible }.map { it.id }
    val newLabel = stringResource(Res.string.new_label)
    LensSidebarPane(modifier = modifier, compact = compact, attached = attached, footer = { AccountRow() }) {
        item(key = "search") {
            LensSidebarRow(stringResource(Res.string.search), LensIcons.Search, route == Screen.Search) {
                DesktopNavigation.navigate(Screen.Search)
            }
        }
        visibleIds.filter { it != NavigationId.LIBRARY }.forEach { id ->
            item(key = id) {
                when (id) {
                    NavigationId.HOME -> {
                        LensSidebarRow(stringResource(Res.string.home), LensPlayerIcons.Home, route == Screen.Home) {
                            onNavigate(id)
                        }
                        LensSidebarRow(
                            newLabel,
                            LensPlayerIcons.New,
                            route is Screen.Browse && route.browseId == NEW_MUSIC_BROWSE_ID,
                        ) {
                            BrowseState.fetchBrowseData(NEW_MUSIC_BROWSE_ID, title = newLabel)
                        }
                    }

                    NavigationId.LISTEN_TOGETHER -> {
                        LensSidebarRow(
                            stringResource(Res.string.jam_title),
                            LensPlayerIcons.People,
                            route == Screen.ListenTogether,
                        ) { onNavigate(id) }
                    }

                    NavigationId.HISTORY -> {
                        LensSidebarRow(
                            stringResource(Res.string.menu_history),
                            MetrolistIcons.Outlined.MusicHistory,
                            route == Screen.History,
                        ) { onNavigate(id) }
                    }

                    NavigationId.STATISTICS -> {
                        LensSidebarRow(
                            stringResource(Res.string.statistics),
                            MetrolistIcons.Outlined.SsidChart,
                            route == Screen.Statistics,
                        ) { onNavigate(id) }
                    }
                }
            }
        }
        if (NavigationId.LIBRARY in visibleIds) {
            lensSidebarLibrary(LibraryState.shownFilter.takeIf { route == Screen.Library }) { filter ->
                LibraryState.requestedFilter = filter
                if (DesktopNavigation.navigator.state.currentRoute != Screen.Library) onNavigate(NavigationId.LIBRARY)
            }
        }
        lensSidebarPlaylists(playlists, (route as? Screen.Playlist)?.id) { id, playlist ->
            PlaylistAlbumState.fetchPlaylistData(id, playlist.thumbnailUrl)
        }
    }
}

/** The account at the foot of the sidebar, which opens the same menu as the picture in the title bar. */
@Composable
private fun AccountRow() {
    LensSidebarAccount(AuthState.profilePicUrl.takeIf { AuthState.isSignedIn }) { onDismiss -> AccountMenu(onDismiss = onDismiss) }
}
