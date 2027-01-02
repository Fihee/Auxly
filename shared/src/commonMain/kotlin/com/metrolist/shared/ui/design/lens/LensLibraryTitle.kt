package com.metrolist.shared.ui.design.lens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.filter_library
import com.metrolist.shared.generated.resources.liked
import com.metrolist.shared.generated.resources.playlists
import com.metrolist.shared.generated.resources.podcasts
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.initialLibraryFilter
import com.metrolist.shared.ui.components.PageBarButton
import com.metrolist.shared.ui.components.pageBackIcon
import org.jetbrains.compose.resources.stringResource

private val TabBarHeight = 76.dp
private val GroupBarHeight = 132.dp

/** The height of the bar with the large title of a tab. One kind of library item has its way back above the title. */
@Composable
fun lensTabBarHeight(isLibrary: Boolean): Dp {
    val isGroup = isLibrary && !usesLensTvLook() && Settings.shared.initialLibraryFilter() != LibraryFilterType.ALL
    return animateDpAsState(if (isGroup) GroupBarHeight else TabBarHeight, MaterialTheme.motionScheme.defaultSpatialSpec()).value
}

/** Keeps the buttons of that bar at the top, where they are on every tab, when the bar is [barHeight] high. */
fun Modifier.lensTabActions(barHeight: Dp): Modifier = offset(y = (TabBarHeight - barHeight) / 2)

/**
 * The title of the Library tab, for the bar above it. Inside one kind of item it is the name of that kind, beside the way
 * back to the whole Library. The Library itself follows [Settings.libraryFilter].
 */
@Composable
fun LensLibraryTitle(modifier: Modifier = Modifier) {
    LensSwap(Settings.shared.initialLibraryFilter()) { filter ->
        val content = @Composable {
            if (filter != LibraryFilterType.ALL) {
                PageBarButton(
                    icon = pageBackIcon(),
                    contentDescription = stringResource(Res.string.back),
                    onClick = { Settings.shared.libraryFilter = LibraryFilterType.ALL },
                    modifier = Modifier.graphicsLayer { translationX = -4.dp.toPx() },
                )
            }
            LensTitle(
                stringResource(
                    when (filter) {
                        LibraryFilterType.TRACKS -> Res.string.songs
                        LibraryFilterType.PLAYLISTS -> Res.string.playlists
                        LibraryFilterType.ARTISTS -> Res.string.artists
                        LibraryFilterType.ALBUMS -> Res.string.albums
                        LibraryFilterType.PODCASTS -> Res.string.podcasts
                        LibraryFilterType.DOWNLOADED -> Res.string.filter_downloaded
                        LibraryFilterType.LIKED -> Res.string.liked
                        LibraryFilterType.ALL, LibraryFilterType.DEFAULT -> Res.string.filter_library
                    },
                ),
            )
        }
        if (usesLensTvLook()) {
            Row(
                modifier.padding(start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { content() }
        } else {
            Column(modifier.padding(start = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}
