package com.metrolist.shared.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.account
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.filter_all
import com.metrolist.shared.generated.resources.filter_library
import com.metrolist.shared.generated.resources.playlists
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.libraryRows
import com.metrolist.shared.ui.components.focusOutline
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.design.lens.LensHighlight
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.lensHighlight
import com.metrolist.shared.ui.design.lens.lensHighlightItem
import com.metrolist.shared.ui.design.lens.lensHoverFill
import com.metrolist.shared.ui.design.lens.lensPaneTint
import com.metrolist.shared.ui.design.lens.rememberLensHighlight
import com.metrolist.shared.ui.design.lens.rememberLensHover
import com.metrolist.shared.ui.design.lens.rememberLensStillBackdrop
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.lensIcon
import com.metrolist.shared.ui.screens.lensLabel
import com.metrolist.shared.ui.screens.libraryContentText
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

val LensSidebarWidth = 232.dp

/** Icons alone, for windows too narrow for the whole sidebar. */
val LensSidebarCompactWidth = 64.dp

private val SidebarShape = RoundedCornerShape(24.dp)
private val SidebarItemCorner = 12.dp
private val SidebarItemShape = RoundedCornerShape(SidebarItemCorner)
private val SidebarItemHeight = 40.dp
private fun Modifier.attachedPane(
    color: Color,
    edge: Color,
) = drawBehind {
    drawRect(color)
    val line = 1.dp.toPx()
    val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - line
    drawRect(edge, Offset(x, 0f), Size(line, size.height))
}

private val LocalLensSidebarCompact = staticCompositionLocalOf { false }
private val LocalSidebarSelection = staticCompositionLocalOf<SidebarSelection?> { null }

/** The chosen row, so that one highlight can slide between the rows. */
private class SidebarSelection {
    var row by mutableStateOf<Any?>(null)
    lateinit var highlight: LensHighlight<Any>
}

/**
 * The glass sidebar of the Lens look, with [footer] held at its lower edge. It floats beside the page, or is [attached]
 * to the edges of a window whose corners are too square for a rounded pane to sit in.
 */
@Composable
fun LensSidebarPane(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    attached: Boolean = false,
    footer: (@Composable () -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val selection = remember { SidebarSelection() }
    selection.highlight = rememberLensHighlight(lifts = false) { selection.row }
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    // No page scrolls below the sidebar, so its glass shows the plain color of the window.
    val backdrop = rememberLensStillBackdrop(scheme.surface) { drawRect(scheme.surface) }
    CompositionLocalProvider(LocalLensSidebarCompact provides compact, LocalSidebarSelection provides selection) {
        Column(
            modifier
                .width(if (compact) LensSidebarCompactWidth else LensSidebarWidth)
                .fillMaxHeight()
                .then(
                    if (attached) {
                        Modifier.attachedPane(lensPaneTint(), scheme.onSurface.copy(alpha = 0.08f))
                    } else {
                        Modifier.lensGlass(SidebarShape, tint = lensPaneTint(), backdrop = backdrop).clip(SidebarShape)
                    },
                )
                .lensHighlight(selection.highlight, scheme.onSurface.copy(alpha = if (isDark) 0.16f else 0.08f), SidebarItemCorner),
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 14.dp),
            ) {
                if (!compact) item(key = "title") { SidebarTitle() }
                content()
            }
            if (footer != null) Box(Modifier.padding(horizontal = 10.dp).padding(bottom = 12.dp)) { footer() }
        }
    }
}

@Composable
private fun SidebarTitle() {
    Text(
        text = stringResource(Res.string.app_name),
        modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun LensSidebarHeading(text: String) {
    if (LocalLensSidebarCompact.current) {
        Spacer(Modifier.height(14.dp))
        return
    }
    Text(
        text = text,
        modifier = Modifier.padding(start = 12.dp, top = 18.dp, bottom = 6.dp).semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
fun LensSidebarRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    LensSidebarItem(label, selected, onClick, modifier) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

/** A playlist with its cover. */
@Composable
fun LensSidebarCoverRow(
    label: String,
    coverUrl: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    coverShape: Shape = RoundedCornerShape(6.dp),
) {
    LensSidebarItem(label, selected, onClick, modifier) {
        AsyncImage(
            url = coverUrl,
            contentDescription = null,
            modifier =
                Modifier
                    .size(26.dp)
                    .clip(coverShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun LensSidebarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit,
) {
    val compact = LocalLensSidebarCompact.current
    val interactionSource = remember { MutableInteractionSource() }
    val hover = rememberLensHover(interactionSource)
    val selection = LocalSidebarSelection.current
    val row = remember { Any() }
    DisposableEffect(selected, selection) {
        if (selected) selection?.row = row
        onDispose { if (selection?.row === row) selection.row = null }
    }
    val onSurface = MaterialTheme.colorScheme.onSurface
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .focusOutline(SidebarItemShape)
                .clip(SidebarItemShape)
                .then(if (selection != null) Modifier.lensHighlightItem(selection.highlight, row) else Modifier)
                .lensHoverFill(hover, onSurface.copy(alpha = 0.08f), SidebarItemShape)
                .hoverable(interactionSource)
                .then(modifier)
                .selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Tab,
                    onClick = onClick,
                ).then(if (compact) Modifier.semantics { contentDescription = label } else Modifier)
                .height(SidebarItemHeight)
                .padding(horizontal = if (compact) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (compact) Arrangement.Center else Arrangement.spacedBy(12.dp),
    ) {
        leading()
        if (!compact) {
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
}

/**
 * The Library under its own heading: all of it, then each kind of item that the user keeps in it. [shown] is the kind on
 * screen, or null while another page is. The saved playlists have a heading of their own.
 */
fun LazyListScope.lensSidebarLibrary(
    shown: LibraryFilterType?,
    onOpen: (LibraryFilterType) -> Unit,
) {
    item(key = "library") {
        val text = libraryContentText()
        val kinds =
            Settings.shared
                .libraryRows()
                .filter { it.visible && it.filter != LibraryFilterType.PLAYLISTS }
                .map { it.filter }
        LensSidebarHeading(stringResource(Res.string.filter_library))
        LensSidebarRow(
            label = stringResource(Res.string.filter_all),
            icon = LensPlayerIcons.Library,
            selected = shown != null && shown !in kinds,
        ) { onOpen(LibraryFilterType.ALL) }
        kinds.forEach { kind ->
            LensSidebarRow(text.lensLabel(LibraryFilter.valueOf(kind.name)), kind.lensIcon, shown == kind) { onOpen(kind) }
        }
    }
}

/** The account at the foot of the sidebar, which opens [menu] like the picture at the top of a page. */
@Composable
fun LensSidebarAccount(
    pictureUrl: String?,
    menu: @Composable (onDismiss: () -> Unit) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val label = stringResource(Res.string.account)
    val onClick = { showMenu = !showMenu }
    Box {
        if (pictureUrl.isNullOrBlank()) {
            LensSidebarRow(label, LensIcons.Person, showMenu, Modifier.navigationPopupSource(), onClick)
        } else {
            LensSidebarCoverRow(label, pictureUrl, showMenu, onClick, Modifier.navigationPopupSource(), CircleShape)
        }
        if (showMenu) menu { showMenu = false }
    }
}

/** Every saved playlist under its own heading. */
fun LazyListScope.lensSidebarPlaylists(
    playlists: List<Playlist>,
    selectedId: String?,
    onOpen: (id: String, playlist: Playlist) -> Unit,
) {
    if (playlists.isEmpty()) return
    item(key = "playlists") { LensSidebarHeading(stringResource(Res.string.playlists)) }
    items(playlists, key = { "playlist_${it.id}" }, contentType = { "playlist" }) { playlist ->
        val id = playlist.playlist.browseId ?: playlist.id
        LensSidebarCoverRow(playlist.title, playlist.thumbnailUrl, selectedId == id, onClick = { onOpen(id, playlist) })
    }
}

/** The saved playlists of [database], newest first. */
@Composable
fun rememberSidebarPlaylists(database: MusicDatabase): List<Playlist> {
    val playlists by remember(database) {
        database.dao().playlistsByCreateDateAsc().map { it.asReversed() }
    }.collectAsState(emptyList())
    return playlists
}
