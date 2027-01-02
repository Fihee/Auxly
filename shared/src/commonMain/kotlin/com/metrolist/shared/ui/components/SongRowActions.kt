package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.semantics.Role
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
@Composable
fun SongRowActions(
    song: SongItem,
    onShowMenu: () -> Unit,
    enabled: Boolean = true,
) {
    if (!usesLensLook()) {
        RowMenuButton(onShowMenu, enabled = enabled)
        return
    }
    val menuLabel = stringResource(Res.string.more_options)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (!song.isPodcast) {
            val liked = SongLikeState.isLikedAsState(song.id)
            RowActionButton({ SongLikeState.toggleLike(song) }, Modifier.size(44.dp), enabled) {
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
        RowActionButton(onShowMenu, Modifier.width(28.dp).navigationPopupSource(), enabled) {
            Icon(MetrolistIcons.Default.MoreVert, menuLabel, Modifier.size(20.dp), tint = muted)
        }
    }
}

/** A round button for list rows. Material's own takes several times longer to set up, which shows when rows fly past. */
@Composable
internal fun RowActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .clickable(enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Opens the menu of a list row. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RowMenuButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
) {
    val icon = @Composable {
        Icon(
            MetrolistIcons.Default.MoreVert,
            contentDescription = stringResource(Res.string.more_options),
            tint = tint.takeOrElse { LocalContentColor.current },
        )
    }
    if (usesLensLook()) {
        RowActionButton(onClick, Modifier.navigationPopupSource(), enabled, icon)
    } else {
        IconButton(onClick, IconButtonDefaults.shapes(), Modifier.navigationPopupSource(), enabled, content = icon)
    }
}
