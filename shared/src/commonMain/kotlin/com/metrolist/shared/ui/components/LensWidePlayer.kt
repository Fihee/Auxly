/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.repeat
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.MiniPlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayNames
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.player.LensIconButton
import com.metrolist.shared.ui.theme.dimmed
import com.metrolist.shared.viewmodels.PlayerPanel
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource

/** What the player capsule on tablets offers beyond the mini player of phones. */
@Immutable
class WidePlayerActions(
    val isShuffled: Boolean,
    val repeatMode: RepeatMode,
    val onToggleShuffle: () -> Unit,
    val onToggleRepeat: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenSound: () -> Unit,
    val onOpenQueue: () -> Unit,
)

internal val LensWidePlayerMaxWidth = 760.dp
internal val LensWidePlayerHeight = 60.dp
private val WideWindowWidth = 720.dp
private val WideWindowHeight = 480.dp
private val AllButtonsWidth = 560.dp
private val ButtonSize = 42.dp

/** Whether the Lens mini player is the long capsule that tablets show beside their sidebar. */
@Composable
fun usesLensWidePlayer(): Boolean {
    if (Settings.shared.miniPlayerType != MiniPlayerType.LENS || LocalIsTv.current) return false
    val window = LocalWindowInfo.current.containerSize
    return with(LocalDensity.current) { window.width.toDp() >= WideWindowWidth && window.height.toDp() >= WideWindowHeight }
}

/** The wide player's actions, or null where the mini player stays small. */
@Composable
fun rememberWidePlayerActions(
    viewModel: PlayerViewModel,
    onExpand: () -> Unit,
): WidePlayerActions? {
    if (!usesLensWidePlayer()) return null
    val state by viewModel.uiState.collectAsState()
    val isShuffled = state.isShuffleOn
    val repeatMode = state.repeatMode.toRepeatMode()
    return remember(viewModel, isShuffled, repeatMode, onExpand) {
        WidePlayerActions(
            isShuffled = isShuffled,
            repeatMode = repeatMode,
            onToggleShuffle = viewModel::toggleShuffle,
            onToggleRepeat = viewModel::toggleRepeat,
            onOpenLyrics = {
                viewModel.setLyricsVisible(true)
                onExpand()
            },
            onOpenSound = {
                viewModel.requestPanel(PlayerPanel.SOUND)
                onExpand()
            },
            onOpenQueue = {
                viewModel.requestPanel(PlayerPanel.QUEUE)
                onExpand()
            },
        )
    }
}

/** The repeat mode behind the number that Media3 uses for it. */
internal fun Int.toRepeatMode(): RepeatMode =
    when (this) {
        1 -> RepeatMode.ONE
        2 -> RepeatMode.ALL
        else -> RepeatMode.OFF
    }

/** Every control of the player in one row, as on the iPad. */
@Composable
internal fun LensWidePlayerContent(
    song: SongItem,
    controls: MiniPlayerControls,
    actions: WidePlayerActions,
    progress: () -> Float,
    progressAvailable: Boolean,
    color: Color,
    marquee: Modifier,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val showsModes = maxWidth >= AllButtonsWidth && controls.playbackEnabled
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            WideTransport(controls, actions, showsModes, color)
            Spacer(Modifier.width(8.dp))
            AsyncImage(
                url = song.previewThumbnailUrl,
                contentDescription = null,
                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    text = song.title,
                    color = color,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = marquee,
                )
                Text(
                    text = song.artists.displayNames(),
                    color = color.dimmed(0.7f),
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = marquee,
                )
                if (progressAvailable) WideProgress(progress, color)
            }
            WideButton(LensPlayerIcons.Lyrics, stringResource(Res.string.lyrics), color, onClick = actions.onOpenLyrics)
            WideButton(LensPlayerIcons.Sound, stringResource(Res.string.equalizer), color, onClick = actions.onOpenSound)
            WideButton(
                LensPlayerIcons.Queue,
                stringResource(Res.string.queue),
                color,
                onClick = actions.onOpenQueue,
            )
        }
    }
}

@Composable
private fun RowScope.WideTransport(
    controls: MiniPlayerControls,
    actions: WidePlayerActions,
    showsModes: Boolean,
    color: Color,
) {
    if (showsModes) {
        WideButton(
            icon = LensIcons.Shuffle,
            label = stringResource(Res.string.shuffle),
            color = color,
            iconSize = 20.dp,
            selected = actions.isShuffled,
            onClick = actions.onToggleShuffle,
        )
    }
    if (controls.canSkipPrevious) {
        WideButton(LensPlayerIcons.Previous, stringResource(Res.string.previous), color, 28.dp, onClick = controls.onSkipPrevious)
    }
    WideButton(
        icon =
            controls.playbackActionIcon
                ?: if (controls.isPlaying) LensPlayerIcons.Pause else LensPlayerIcons.Play,
        label = controls.playbackActionLabel ?: stringResource(if (controls.isPlaying) Res.string.pause else Res.string.play),
        color = color,
        iconSize = 32.dp,
        onClick = controls.onTogglePlay,
    )
    if (controls.canSkipNext) {
        WideButton(LensPlayerIcons.Next, stringResource(Res.string.next), color, 28.dp, onClick = controls.onSkipNext)
    }
    if (showsModes) {
        WideButton(
            icon = if (actions.repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else LensPlayerIcons.Repeat,
            label = stringResource(Res.string.repeat),
            color = color,
            iconSize = 20.dp,
            selected = actions.repeatMode != RepeatMode.OFF,
            onClick = actions.onToggleRepeat,
        )
    }
}

@Composable
private fun WideButton(
    icon: ImageVector,
    label: String,
    color: Color,
    iconSize: Dp = 22.dp,
    selected: Boolean? = null,
    onClick: () -> Unit,
) {
    LensIconButton(
        icon = icon,
        label = label,
        color = color,
        onClick = onClick,
        modifier = Modifier.size(ButtonSize),
        selected = selected,
        circleSize = 34.dp,
        iconSize = iconSize,
    )
}

@Composable
private fun WideProgress(
    progress: () -> Float,
    color: Color,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Spacer(
        Modifier
            .padding(top = 4.dp)
            .fillMaxWidth()
            .height(3.dp)
            .drawBehind {
                val corner = CornerRadius(size.height / 2)
                drawRoundRect(color.copy(alpha = 0.2f), cornerRadius = corner)
                val width = size.width * progress()
                drawRoundRect(
                    color = color,
                    topLeft = Offset(if (isRtl) size.width - width else 0f, 0f),
                    size = Size(width, size.height),
                    cornerRadius = corner,
                )
            },
    )
}
