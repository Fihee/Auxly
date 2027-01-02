/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.metrolist.desktop.state.content.BrowseState
import com.metrolist.desktop.state.content.LibraryState
import com.metrolist.desktop.state.content.PlaylistAlbumState
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.generated.resources.Res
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
import com.metrolist.shared.ui.navigation.NEW_MUSIC_BROWSE_ID
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext

internal val LensSidebarWidth = 232.dp

/** The sidebar of the Lens look: the pages, the parts of the library and every saved playlist. */
@Composable
internal fun LensSidebar(
    route: Screen,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playlists by remember {
        GlobalContext
            .get()
            .get<MusicDatabase>()
            .dao()
            .playlistsByCreateDateAsc()
            .map { it.asReversed() }
    }.collectAsState(emptyList())
    val visibleIds = LibraryState.sidebarNavItems.filter { it.visible }.map { it.id }
    val newLabel = stringResource(Res.string.new_label)
    Surface(
        modifier = modifier.width(LensSidebarWidth).fillMaxHeight(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        LazyColumn(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 14.dp)) {
            item(key = "title") {
                Text(
                    text = stringResource(Res.string.app_name),
                    modifier = Modifier.padding(start = 10.dp, bottom = 12.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            item(key = "search") {
                SidebarRow(stringResource(Res.string.search), MetrolistIcons.Default.Search, route == Screen.Search) {
                    UiState.showFloatingSearch = true
                }
            }
            visibleIds.filter { it != NavigationId.LIBRARY }.forEach { id ->
                item(key = id) {
                    when (id) {
                        NavigationId.HOME -> {
                            SidebarRow(stringResource(Res.string.home), MetrolistIcons.Default.Home, route == Screen.Home) {
                                onNavigate(id)
                            }
                            SidebarRow(
                                newLabel,
                                MetrolistIcons.Filled.GridView,
                                route is Screen.Browse && route.browseId == NEW_MUSIC_BROWSE_ID,
                            ) {
                                BrowseState.fetchBrowseData(NEW_MUSIC_BROWSE_ID, title = newLabel)
                            }
                        }

                        NavigationId.LISTEN_TOGETHER -> {
                            SidebarRow(
                                stringResource(Res.string.jam_title),
                                MetrolistIcons.Outlined.Group,
                                route == Screen.ListenTogether,
                            ) { onNavigate(id) }
                        }

                        NavigationId.HISTORY -> {
                            SidebarRow(
                                stringResource(Res.string.menu_history),
                                MetrolistIcons.Outlined.MusicHistory,
                                route == Screen.History,
                            ) { onNavigate(id) }
                        }

                        NavigationId.STATISTICS -> {
                            SidebarRow(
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
                    SidebarHeading(stringResource(Res.string.filter_library))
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
            if (playlists.isNotEmpty()) {
                item(key = "playlists") { SidebarHeading(stringResource(Res.string.playlists)) }
                items(playlists, key = { "playlist_${it.id}" }, contentType = { "playlist" }) { PlaylistRow(it, route) }
            }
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
    SidebarRow(label, icon, route == Screen.Library && LibraryState.shownFilter == filter) {
        LibraryState.requestedFilter = filter
        if (DesktopNavigation.navigator.state.currentRoute != Screen.Library) onNavigate(NavigationId.LIBRARY)
    }
}

@Composable
private fun PlaylistRow(
    playlist: Playlist,
    route: Screen,
) {
    val id = playlist.playlist.browseId ?: playlist.id
    SidebarItem(
        label = playlist.title,
        selected = route is Screen.Playlist && route.id == id,
        onClick = { PlaylistAlbumState.fetchPlaylistData(id, playlist.thumbnailUrl) },
    ) {
        AsyncImage(
            url = playlist.thumbnailUrl,
            contentDescription = null,
            modifier =
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun SidebarHeading(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(start = 10.dp, top = 18.dp, bottom = 6.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun SidebarRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    SidebarItem(label, selected, onClick) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SidebarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val onSurface = MaterialTheme.colorScheme.onSurface
    val background by animateColorAsState(
        onSurface.copy(
            alpha =
                when {
                    selected -> 0.14f
                    hovered -> 0.07f
                    else -> 0f
                },
        ),
        label = "sidebarItem",
    )
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(background)
                .hoverable(interactionSource)
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ).height(38.dp)
                .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Text(
            text = label,
            color = onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
