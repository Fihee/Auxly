/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.LyricsState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.close_miniplayer
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.open_miniplayer
import com.metrolist.shared.generated.resources.playback_reconnecting
import com.metrolist.shared.generated.resources.player_play_on
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.shortcut_key_device_connect
import com.metrolist.shared.generated.resources.shortcut_key_fullscreen
import com.metrolist.shared.generated.resources.shortcut_key_lyrics
import com.metrolist.shared.generated.resources.shortcut_key_queue
import com.metrolist.shared.generated.resources.shortcut_key_repeat
import com.metrolist.shared.generated.resources.shortcut_key_shuffle
import com.metrolist.shared.generated.resources.shortcut_key_video
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.video_viewer
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.isLikedAsState
import com.metrolist.shared.ui.components.repeatContentDescription
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.lensPaneTint
import com.metrolist.shared.ui.icons.LensIcons
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.CursorContextMenuState
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
import com.metrolist.shared.ui.player.DesktopLensButton
import com.metrolist.shared.ui.player.DesktopLensVolume
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.stringResource

private val BarHeight = 64.dp
private val BarMargin = 12.dp
private val MaximumWidth = 1000.dp

/** The bar with the space around it. */
internal val LensBottomPlayerHeight = BarHeight + BarMargin * 2

// What a narrow bar leaves out stays in its menu and in the full player, which the cover opens.
private val TransportModesWidth = 620.dp
private val SoundButtonsWidth = 740.dp
private val VolumeWidth = 860.dp
private val DeviceButtonsWidth = 1280.dp
private val WindowButtonsWidth = 1280.dp
private val TimesWidth = 1400.dp
private val ButtonSize = 40.dp

/** The floating player bar of the Lens look. */
@Composable
internal fun LensBottomPlayer(toggleWindowFullscreen: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val barWidth = maxWidth
        val menu = rememberCursorContextMenuState()
        val dialogs = remember { PlayerDialogState() }
        Row(
            modifier =
                Modifier
                    .padding(BarMargin)
                    .widthIn(max = MaximumWidth)
                    .fillMaxWidth()
                    // Small text sits on the bar, so bright covers behind it must not show through as much as on a button.
                    .lensGlass(CircleShape, tint = lensPaneTint().copy(alpha = 0.5f), blur = 12.dp)
                    .clip(CircleShape)
                    .cursorContextMenu(menu)
                    .height(BarHeight)
                    .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!ListenTogetherState.isListenTogetherGuest()) {
                LensBarTransport(showModes = barWidth >= TransportModesWidth)
                Spacer(Modifier.width(12.dp))
            }
            PlayerBarCover(44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                LensBarTitle()
                StandardPlayerProgress(MaterialTheme.colorScheme, compact = true, showTimes = barWidth >= TimesWidth)
            }
            LensBarSongButtons(menu, dialogs)
            LensBarButtons(dialogs, barWidth, toggleWindowFullscreen)
        }
        PlayerDialogs(dialogs)
    }
}

@Composable
private fun LensBarTransport(showModes: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    if (showModes) {
        DesktopLensButton(
            icon = LensIcons.Shuffle,
            label = stringResource(Res.string.shuffle),
            color = color,
            selected = PlayerState.shuffleEnabled,
            shortcut = stringResource(Res.string.shortcut_key_shuffle),
            iconSize = 18.dp,
            modifier = Modifier.size(ButtonSize),
            onClick = { PlayerState.toggleShuffle() },
        )
    }
    LensTransportControls(
        color = color,
        buttonSize = 42.dp,
        iconSize = 30.dp,
        playButtonSize = 46.dp,
        playIconSize = 34.dp,
        spacing = 0.dp,
        modifier = Modifier.width(136.dp),
    )
    if (showModes) {
        DesktopLensButton(
            icon = if (PlayerState.repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else LensPlayerIcons.Repeat,
            label = repeatContentDescription(PlayerState.repeatMode),
            color = color,
            selected = PlayerState.repeatMode != RepeatMode.OFF,
            shortcut = stringResource(Res.string.shortcut_key_repeat),
            iconSize = 18.dp,
            modifier = Modifier.size(ButtonSize),
            onClick = { PlayerState.cycleRepeatMode() },
        )
    }
}

@Composable
private fun LensBarTitle() {
    if (PlayerState.isReconnecting) {
        Text(
            stringResource(Res.string.playback_reconnecting),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    } else {
        PlayerBarTrackText(
            titleStyle = MaterialTheme.typography.bodyMedium,
            artistStyle = MaterialTheme.typography.bodySmall,
            colorScheme = MaterialTheme.colorScheme,
        )
    }
}

@Composable
private fun LensBarSongButtons(
    menu: CursorContextMenuState,
    dialogs: PlayerDialogState,
) {
    val color = MaterialTheme.colorScheme.onSurface
    val isLiked = PlayerState.currentTrack?.let { SongLikeState.isLikedAsState(it.id) } == true
    DesktopLensButton(
        icon = if (isLiked) LensPlayerIcons.StarFilled else LensPlayerIcons.Star,
        label = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
        color = color,
        iconSize = 20.dp,
        modifier = Modifier.size(ButtonSize),
        onClick = { PlayerState.currentTrack?.let { PlayerState.toggleLike(it) } },
    )
    Box {
        DesktopLensButton(
            icon = MetrolistIcons.Default.MoreHoriz,
            label = stringResource(Res.string.more_options),
            color = color,
            iconSize = 20.dp,
            modifier = Modifier.size(ButtonSize),
            onClick = menu::openAnchored,
        )
        PlayerBarMenu(
            menu = menu,
            onShowDetails = { dialogs.showDetails = true },
            onShowSleepTimer = { dialogs.showSleep = true },
        )
    }
}

@Composable
private fun LensBarButtons(
    dialogs: PlayerDialogState,
    barWidth: Dp,
    onFullscreen: () -> Unit,
) {
    val color = MaterialTheme.colorScheme.onSurface
    val castConnection =
        remember {
            PlayerState.castManager.state
                .map { it.isConnected }
                .distinctUntilChanged()
        }
    val isCasting by castConnection.collectAsState(PlayerState.castManager.state.value.isConnected)
    val deviceConnectState by DesktopDeviceConnect.manager.remote.state
        .collectAsState()
    Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        DesktopLensButton(
            icon = LensPlayerIcons.Lyrics,
            label = stringResource(Res.string.lyrics),
            color = color,
            selected = UiState.showLyricsDrawer,
            shortcut = stringResource(Res.string.shortcut_key_lyrics),
            iconSize = 20.dp,
            modifier = Modifier.size(ButtonSize),
            onClick = { LyricsState.toggleLyricsDrawer() },
        )
        if (barWidth >= SoundButtonsWidth) {
            DesktopLensButton(
                icon = LensPlayerIcons.Sound,
                label = stringResource(Res.string.equalizer),
                color = color,
                iconSize = 20.dp,
                modifier = Modifier.size(ButtonSize),
                onClick = { dialogs.showEqualizer = true },
            )
        }
        DesktopLensButton(
            icon = LensPlayerIcons.Queue,
            label = stringResource(Res.string.queue),
            color = color,
            selected = UiState.showPersistentPlayerDrawer,
            shortcut = stringResource(Res.string.shortcut_key_queue),
            iconSize = 20.dp,
            modifier = Modifier.size(ButtonSize),
            onClick = UiState::togglePersistentPlayerDrawer,
        )
        if (barWidth >= SoundButtonsWidth && !ListenTogetherState.isListenTogetherGuest() && Settings.shared.isPlayerCastButtonVisible) {
            DesktopLensButton(
                icon = LensPlayerIcons.PlayOn,
                label = stringResource(Res.string.player_play_on),
                color = color,
                selected = isCasting,
                iconSize = 20.dp,
                modifier = Modifier.size(ButtonSize),
                onClick = { dialogs.showCast = true },
            )
        }
        if (barWidth >= DeviceButtonsWidth) {
            DesktopLensButton(
                icon = MetrolistIcons.Outlined.Devices,
                label = stringResource(Res.string.device_connect_title),
                color = color,
                selected = UiState.showDeviceConnectPanel || deviceConnectState.sessionId != null,
                shortcut = stringResource(Res.string.shortcut_key_device_connect),
                iconSize = 20.dp,
                modifier = Modifier.size(ButtonSize),
                onClick = UiState::toggleDeviceConnectPanel,
            )
        }
        if (barWidth >= WindowButtonsWidth && shouldShowVideoButton() && Settings.shared.showPlayerVideoButton) {
            DesktopLensButton(
                icon = MetrolistIcons.Filled.Movie,
                label = stringResource(Res.string.video_viewer),
                color = color,
                selected = UiState.showVideoViewer,
                shortcut = stringResource(Res.string.shortcut_key_video),
                iconSize = 20.dp,
                modifier = Modifier.size(ButtonSize),
                onClick = { PlayerState.requestVideoMode() },
            )
        }
        DesktopLensButton(
            icon = MetrolistIcons.Filled.PictureInPicture,
            label = stringResource(if (PlayerState.showMiniplayer) Res.string.close_miniplayer else Res.string.open_miniplayer),
            color = color,
            selected = PlayerState.showMiniplayer,
            iconSize = 20.dp,
            modifier = Modifier.size(ButtonSize),
            onClick = { PlayerState.showMiniplayer = !PlayerState.showMiniplayer },
        )
        if (barWidth >= WindowButtonsWidth) {
            DesktopLensButton(
                icon = if (PlayerState.isFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                label = stringResource(if (PlayerState.isFullscreen) Res.string.exit_fullscreen else Res.string.fullscreen),
                color = color,
                selected = PlayerState.isFullscreen,
                shortcut = stringResource(Res.string.shortcut_key_fullscreen),
                iconSize = 20.dp,
                modifier = Modifier.size(ButtonSize),
                onClick = onFullscreen,
            )
        }
        if (barWidth >= VolumeWidth) {
            DesktopLensVolume(
                volume = PlayerState.volume,
                onVolumeChange = { PlayerState.setVolumeLevel(it) },
                color = color,
                modifier = Modifier.width(112.dp).padding(start = 4.dp),
                onToggleMute = ::togglePlayerMute,
            )
        }
    }
}
