/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import com.metrolist.shared.ui.navigation.rememberSidebarPlaylists
import com.metrolist.shared.ui.navigation.lensSidebarPlaylists
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.filter_all
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.filter_library
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.generated.resources.menu_history
import com.metrolist.shared.generated.resources.new_label
import com.metrolist.shared.generated.resources.playlists
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.NavigationId
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.LensSidebarCoverRow
import com.metrolist.shared.ui.navigation.LensSidebarHeading
import com.metrolist.shared.ui.navigation.LensSidebarPane
import com.metrolist.shared.ui.navigation.LensSidebarRow
import com.metrolist.shared.ui.navigation.NEW_MUSIC_BROWSE_ID
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.navigation.navigationPopupSource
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
) {
    val playlists = rememberSidebarPlaylists(remember { GlobalContext.get().get<MusicDatabase>() })
    val visibleIds = LibraryState.sidebarNavItems.filter { it.visible }.map { it.id }
    val newLabel = stringResource(Res.string.new_label)
    LensSidebarPane(modifier = modifier, compact = compact, footer = { AccountRow() }) {
        item(key = "search") {
            LensSidebarRow(stringResource(Res.string.search), MetrolistIcons.Default.Search, route == Screen.Search) {
                UiState.showFloatingSearch = true
            }
        }
        visibleIds.filter { it != NavigationId.LIBRARY }.forEach { id ->
            item(key = id) {
                when (id) {
                    NavigationId.HOME -> {
                        LensSidebarRow(stringResource(Res.string.home), MetrolistIcons.Default.Home, route == Screen.Home) {
                            onNavigate(id)
                        }
                        LensSidebarRow(
                            newLabel,
                            MetrolistIcons.Filled.GridView,
                            route is Screen.Browse && route.browseId == NEW_MUSIC_BROWSE_ID,
                        ) {
                            BrowseState.fetchBrowseData(NEW_MUSIC_BROWSE_ID, title = newLabel)
                        }
                    }

                    NavigationId.LISTEN_TOGETHER -> {
                        LensSidebarRow(
                            stringResource(Res.string.jam_title),
                            MetrolistIcons.Outlined.Group,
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
            item(key = "library") {
                LensSidebarHeading(stringResource(Res.string.filter_library))
                LibraryRow(
                    LibraryFilterType.ALL,
                    stringResource(Res.string.filter_all),
                    MetrolistIcons.Outlined.LibraryMusic,
                    route,
                    onNavigate,
                )
                LibraryRow(
                    LibraryFilterType.ARTISTS,
                    stringResource(Res.string.artists),
                    MetrolistIcons.Outlined.Person,
                    route,
                    onNavigate,
                )
                LibraryRow(
                    LibraryFilterType.ALBUMS,
                    stringResource(Res.string.albums),
                    MetrolistIcons.Outlined.Album,
                    route,
                    onNavigate,
                )
                LibraryRow(
                    LibraryFilterType.TRACKS,
                    stringResource(Res.string.songs),
                    MetrolistIcons.Outlined.MusicNote,
                    route,
                    onNavigate,
                )
                LibraryRow(
                    LibraryFilterType.DOWNLOADED,
                    stringResource(Res.string.filter_downloaded),
                    MetrolistIcons.Outlined.Download,
                    route,
                    onNavigate,
                )
            }
        }
        lensSidebarPlaylists(playlists, (route as? Screen.Playlist)?.id) { id, playlist ->
            PlaylistAlbumState.fetchPlaylistData(id, playlist.thumbnailUrl)
        }
    }
}

@Composable
private fun LibraryRow(
    filter: LibraryFilterType,
    label: String,
    icon: ImageVector,
    route: Screen,
    onNavigate: (String) -> Unit,
) {
    LensSidebarRow(label, icon, route == Screen.Library && LibraryState.shownFilter == filter) {
        LibraryState.requestedFilter = filter
        if (DesktopNavigation.navigator.state.currentRoute != Screen.Library) onNavigate(NavigationId.LIBRARY)
    }
}

/** The account at the foot of the sidebar, which opens the same menu as the picture in the title bar. */
@Composable
private fun AccountRow() {
    var showMenu by remember { mutableStateOf(false) }
    val picture = AuthState.profilePicUrl.takeIf { AuthState.isSignedIn && !it.isNullOrBlank() }
    val label = stringResource(Res.string.account)
    val onClick = { showMenu = !showMenu }
    Box {
        if (picture != null) {
            LensSidebarCoverRow(label, picture, showMenu, onClick, Modifier.navigationPopupSource(), CircleShape)
        } else {
            LensSidebarRow(label, MetrolistIcons.Outlined.AccountCircle, showMenu, Modifier.navigationPopupSource(), onClick)
        }
        if (showMenu) AccountMenu(onDismiss = { showMenu = false })
    }
}
