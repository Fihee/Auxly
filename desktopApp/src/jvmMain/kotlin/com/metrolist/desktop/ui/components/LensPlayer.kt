package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutBoundsHolder
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.app.DesktopNavigation
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.player_play_on
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.shortcut_key_lyrics
import com.metrolist.shared.generated.resources.shortcut_key_queue
import com.metrolist.shared.generated.resources.shortcut_key_repeat
import com.metrolist.shared.generated.resources.shortcut_key_shuffle
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.VintagePlayerControls
import com.metrolist.shared.ui.components.VintagePlayerControlsText
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.components.repeatContentDescription
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.player.DesktopLensButton
import com.metrolist.shared.ui.player.DesktopLensVolume
import com.metrolist.shared.ui.player.LensTitleActions
import com.metrolist.shared.ui.player.nextIcon
import com.metrolist.shared.ui.player.previousIcon
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

/** Room that the buttons in the corners of a wide Lens player take at its bottom. */
internal val LensCornerButtonsHeight = 80.dp

/** What the controls need with a line of lyrics above them. The cover takes the rest. */
private val LensControlsHeight = 345.dp

/** The whole cover with its controls underneath, all in one column. Needs a parent that scrolls when [availableHeight] is small. */
@Composable
internal fun LensPlayerContent(
    currentTrack: SongItem?,
    availableHeight: Dp,
    toggleWindowFullscreen: () -> Unit,
    modifier: Modifier = Modifier,
    titleViewport: LayoutBoundsHolder? = null,
) {
    val playerMenu = rememberCursorContextMenuState()
    val dialogs = remember { PlayerDialogState() }
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val color = playerContentColor()
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().cursorContextMenu(playerMenu),
        contentAlignment = Alignment.Center,
    ) {
        val columnWidth = minOf((availableHeight * 0.54f).coerceAtLeast(320.dp), (maxWidth - 48.dp).coerceAtLeast(0.dp), 600.dp)
        Column(
            modifier = Modifier.width(columnWidth).heightIn(max = availableHeight.coerceAtLeast(LensControlsHeight)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The controls are measured first, so a short window makes only the cover smaller.
            FullscreenArtwork(
                currentTrack,
                modifier = Modifier.weight(1f, fill = false).aspectRatio(playerArtworkRatio(currentTrack)),
                visible = true,
            )
            ActiveLyricsLine(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Spacer(Modifier.height(20.dp))
            PlayerTrackHeader(
                currentTrack = currentTrack,
                textColor = color,
                titleStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
                artistStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp, lineHeight = 22.sp),
                titleViewport = titleViewport,
                actions = {
                    PlayerMoreMenu(
                        playerMenu = playerMenu,
                        dialogs = dialogs,
                        overflowActions = lensMenuActions(dialogs, toggleWindowFullscreen, playerMenu::dismiss),
                    ) {
                        LensTitleActions(
                            isLiked = currentTrack?.let { SongLikeState.isLikedAsState(it.id) } == true,
                            onToggleLike = { currentTrack?.let { PlayerState.toggleLike(it) } },
                            onShowPlayerMenu = playerMenu::openAnchored,
                            color = color,
                        )
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            PlayerProgressSection(MaterialTheme.typography.bodySmall)
            if (!isListenTogetherGuest) {
                Spacer(Modifier.height(8.dp))
                LensTransportRow(color)
            }
            Spacer(Modifier.height(8.dp))
            DesktopLensVolume(
                volume = PlayerState.volume,
                onVolumeChange = PlayerState::setVolumeLevel,
                onToggleMute = ::togglePlayerMute,
                color = color,
                modifier = Modifier.focusProperties { canFocus = !UiState.videoFullscreenObscuresPlayer },
            )
        }
    }
    PlayerDialogs(dialogs)
}

internal fun togglePlayerMute() {
    val volume = PlayerState.volume
    if (volume > 0f) PlayerState.previousVolume = volume
    PlayerState.setVolumeLevel(if (volume > 0f) 0f else PlayerState.previousVolume)
}

@Composable
private fun LensTransportRow(color: Color) {
    val repeatMode = PlayerState.repeatMode
    Row(
        modifier = Modifier.fillMaxWidth().focusProperties { canFocus = !UiState.videoFullscreenObscuresPlayer },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DesktopLensButton(
            icon = MetrolistIcons.Rounded.Shuffle,
            label = stringResource(Res.string.shuffle),
            color = color,
            selected = PlayerState.shuffleEnabled,
            shortcut = stringResource(Res.string.shortcut_key_shuffle),
            iconSize = 20.dp,
            onClick = PlayerState::toggleShuffle,
        )
        LensTransportControls(color = color, modifier = Modifier.weight(1f))
        DesktopLensButton(
            icon = if (repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
            label = repeatContentDescription(repeatMode),
            color = color,
            selected = repeatMode != RepeatMode.OFF,
            shortcut = stringResource(Res.string.shortcut_key_repeat),
            iconSize = 20.dp,
            onClick = PlayerState::cycleRepeatMode,
        )
    }
}

/** Skip and play buttons without containers. */
@Composable
internal fun LensTransportControls(
    color: Color,
    modifier: Modifier = Modifier,
    buttonSize: Dp = 56.dp,
    iconSize: Dp = 44.dp,
    playButtonSize: Dp = 64.dp,
    playIconSize: Dp = 52.dp,
    spacing: Dp = 12.dp,
    onUserInteract: () -> Unit = {},
) {
    VintagePlayerControls(
        text =
            VintagePlayerControlsText(
                previous = stringResource(Res.string.previous),
                play = stringResource(Res.string.play),
                pause = stringResource(Res.string.pause),
                next = stringResource(Res.string.next),
            ),
        isPlaying = PlayerState.isPlaying,
        isLoading = PlayerState.isPlaybackLoading,
        onSkipPrevious =
            if (PlayerState.canSkipPrevious) {
                {
                    onUserInteract()
                    PlayerState.skipPrevious()
                }
            } else {
                null
            },
        onTogglePlay = {
            onUserInteract()
            PlayerState.togglePlay()
        },
        onSkipNext = {
            onUserInteract()
            PlayerState.skipNext()
        },
        sideButtonColor = color,
        buttonSize = buttonSize,
        iconSize = iconSize,
        playButtonSize = playButtonSize,
        playIconSize = playIconSize,
        spacing = spacing,
        previousIcon = PlayerType.LENS.previousIcon,
        nextIcon = PlayerType.LENS.nextIcon,
        modifier = modifier,
    )
}

/** Where the music plays and who listens along on the left, and the panels of the player on the right. */
@Composable
internal fun LensCornerButtons(
    color: Color,
    modifier: Modifier = Modifier,
) {
    val dialogs = remember { PlayerDialogState() }
    val castConnection =
        remember {
            PlayerState.castManager.state
                .map { it.isConnected }
                .distinctUntilChanged()
        }
    val isCasting by castConnection.collectAsState(PlayerState.castManager.state.value.isConnected)
    Row(
        modifier = modifier.fillMaxWidth().focusProperties { canFocus = !UiState.videoFullscreenObscuresPlayer },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!ListenTogetherState.isListenTogetherGuest() && Settings.shared.isPlayerCastButtonVisible) {
            DesktopLensButton(
                icon = MetrolistIcons.Outlined.Airplay,
                label = stringResource(Res.string.player_play_on),
                color = color,
                selected = isCasting,
                onClick = { dialogs.showCast = true },
            )
        }
        if (Settings.shared.listenTogetherEnabled) {
            DesktopLensButton(
                icon = MetrolistIcons.Outlined.Group,
                label = stringResource(Res.string.listen_together),
                color = color,
                onClick = {
                    PlayerState.exitExpanded()
                    DesktopNavigation.navigate(Screen.ListenTogether)
                },
            )
        }
        Box(Modifier.weight(1f))
        DesktopLensButton(
            icon = MetrolistIcons.Outlined.Lyrics,
            label = stringResource(Res.string.lyrics),
            color = color,
            selected = UiState.showLyricsDrawer,
            shortcut = stringResource(Res.string.shortcut_key_lyrics),
            onClick = { LyricsState.toggleLyricsDrawer() },
        )
        DesktopLensButton(
            icon = MetrolistIcons.Outlined.Equalizer,
            label = stringResource(Res.string.equalizer),
            color = color,
            onClick = { dialogs.showEqualizer = true },
        )
        DesktopLensButton(
            icon = MetrolistIcons.AutoMirrored.Filled.QueueMusic,
            label = stringResource(Res.string.queue),
            color = color,
            selected = UiState.showPersistentPlayerDrawer,
            shortcut = stringResource(Res.string.shortcut_key_queue),
            onClick = UiState::togglePersistentPlayerDrawer,
        )
    }
    PlayerDialogs(dialogs)
}
