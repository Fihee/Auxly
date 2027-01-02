package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.design.lens.LensSwap
import com.metrolist.shared.ui.design.lens.usesLensLook
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import org.jetbrains.compose.resources.stringResource

private val LikedColor = Color(0xFFFF4D6A)

/** The end of a song row on an album or playlist: the menu and, in Lens, the heart before it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SongRowActions(
    song: SongItem,
    onShowMenu: () -> Unit,
    enabled: Boolean = true,
) {
    val menuLabel = stringResource(Res.string.more_options)
    if (!usesLensLook()) {
        IconButton(
            onClick = onShowMenu,
            modifier = Modifier.navigationPopupSource(),
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(MetrolistIcons.Default.MoreVert, menuLabel)
        }
        return
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!song.isPodcast) {
            val liked = SongLikeState.isLikedAsState(song.id)
            IconButton(
                onClick = { SongLikeState.toggleLike(song) },
                modifier = Modifier.size(44.dp),
                enabled = enabled,
                shapes = IconButtonDefaults.shapes(),
            ) {
                LensSwap(liked) {
                    Icon(
                        LensIcons.HeartFilled,
                        stringResource(if (it) Res.string.unlike else Res.string.action_like),
                        Modifier.size(20.dp),
                        tint = if (it) LikedColor else muted.copy(alpha = 0.6f),
                    )
                }
            }
        }
        IconButton(
            onClick = onShowMenu,
            modifier = Modifier.width(28.dp).navigationPopupSource(),
            enabled = enabled,
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(MetrolistIcons.Default.MoreVert, menuLabel, Modifier.size(20.dp), tint = muted)
        }
    }
}
