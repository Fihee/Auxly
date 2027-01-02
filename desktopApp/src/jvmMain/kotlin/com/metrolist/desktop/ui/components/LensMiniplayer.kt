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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.state.content.ArtistState
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.utils.ComposeTrayManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close_miniplayer
import com.metrolist.shared.generated.resources.enter_focus_mode
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.no_track_playing
import com.metrolist.shared.generated.resources.pin_miniplayer
import com.metrolist.shared.generated.resources.tray_show_window
import com.metrolist.shared.generated.resources.unpin_miniplayer
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ArtistSubtitle
import com.metrolist.shared.ui.components.playbackMarquee
import com.metrolist.shared.ui.design.lens.LensPlayerBackground
import com.metrolist.shared.ui.design.lens.LocalLensBackdrop
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.onLensBackdrop
import com.metrolist.shared.ui.design.lens.rememberLensArtBackdrop
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.player.DesktopLensButton
import org.jetbrains.compose.resources.stringResource

/**
 * The miniplayer of the Lens look: the cover fills one side and its colors fill the rest. A wide window puts the cover
 * beside the controls, a tall one puts it above them, and a small one drops it.
 */
@Composable
internal fun LensMiniplayer(lyrics: @Composable (Modifier) -> Unit) {
    val coverUrl = PlayerState.currentArtworkUrl
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.onLensBackdrop()) {
        CompositionLocalProvider(LocalLensBackdrop provides rememberLensArtBackdrop(coverUrl)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val width = maxWidth
                val height = maxHeight
                LensPlayerBackground(coverUrl)
                when {
                    width < MinimumCoverWidth || height < MinimumCoverHeight -> {
                        MiniControls(height, lyrics, Modifier.fillMaxSize())
                    }

                    height > width * 0.8f -> {
                        Column(Modifier.fillMaxSize()) {
                            MiniCover(Modifier.fillMaxWidth().weight(1f))
                            val controlsHeight =
                                TallControlsHeight + if (Settings.shared.showLyricsOnPlayer) LyricsHeight else 0.dp
                            MiniControls(controlsHeight, lyrics, Modifier.fillMaxWidth().height(controlsHeight))
                        }
                    }

                    else -> {
                        Row(Modifier.fillMaxSize()) {
                            MiniCover(Modifier.fillMaxHeight().width(minOf(height, width * 0.42f)))
                            MiniControls(height, lyrics, Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
                WindowButtons(Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
    }
}

private val MinimumCoverWidth = 340.dp
private val MinimumCoverHeight = 110.dp
private val TallControlsHeight = 164.dp
private val LyricsHeight = 72.dp

@Composable
private fun MiniCover(modifier: Modifier) {
    Box(modifier) {
        AsyncImage(
            url = PlayerState.currentArtworkUrl ?: "",
            artworkPreview = PlayerState.artworkPreview,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        GlassButton(
            icon = MetrolistIcons.Outlined.Fullscreen,
            label = stringResource(Res.string.enter_focus_mode),
            onClick = { Settings.shared.miniplayerFocusMode = true },
            modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
        )
    }
}

@Composable
private fun WindowButtons(modifier: Modifier) {
    val pinned = Settings.shared.miniplayerPinned
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GlassButton(
            icon = MetrolistIcons.Filled.PushPin,
            label = stringResource(if (pinned) Res.string.unpin_miniplayer else Res.string.pin_miniplayer),
            onClick = { Settings.shared.miniplayerPinned = !pinned },
            selected = pinned,
        )
        GlassButton(
            icon = LensPlayerIcons.Remove,
            label = stringResource(Res.string.close_miniplayer),
            onClick = { PlayerState.showMiniplayer = false },
        )
    }
}

@Composable
internal fun GlassButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
) {
    Box(modifier.lensGlass(CircleShape)) {
        DesktopLensButton(icon = icon, label = label, color = Color.White, selected = selected, iconSize = 16.dp, onClick = onClick)
    }
}

@Composable
private fun MiniControls(
    height: Dp,
    lyrics: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    val isGuest = ListenTogetherState.isListenTogetherGuest()
    Column(modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.Center) {
        // The pin and close buttons float over the end of the first lines.
        Column(Modifier.padding(end = 92.dp)) {
            Text(
                text = PlayerState.currentTrack?.title ?: stringResource(Res.string.no_track_playing),
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.playbackMarquee(iterations = 1, initialDelayMillis = 10000, velocity = 30.dp),
            )
            if (height >= MetadataMinimumHeight) {
                ArtistSubtitle(
                    artists = PlayerState.currentTrack?.artists.orEmpty(),
                    onArtistClick = { artistId ->
                        ArtistState.fetchArtistData(artistId)
                        ComposeTrayManager.showWindow()
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.72f),
                )
            }
        }
        if (Settings.shared.showLyricsOnPlayer && height >= LyricsMinimumHeight) {
            lyrics(Modifier.fillMaxWidth().weight(1f))
        }
        if (height >= ProgressMinimumHeight) {
            MiniplayerProgress(
                colorScheme = MaterialTheme.colorScheme,
                enabled = !isGuest,
                lensColor = Color.White,
                modifier = Modifier.fillMaxWidth().height(28.dp),
            )
        } else {
            Spacer(Modifier.height(6.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            DesktopLensButton(
                icon = LensPlayerIcons.Lyrics,
                label = stringResource(Res.string.lyrics),
                color = Color.White,
                selected = Settings.shared.showLyricsOnPlayer,
                iconSize = 20.dp,
                onClick = { Settings.shared.showLyricsOnPlayer = !Settings.shared.showLyricsOnPlayer },
            )
            if (!isGuest) {
                LensTransportControls(
                    color = Color.White,
                    buttonSize = 40.dp,
                    iconSize = 30.dp,
                    playButtonSize = 44.dp,
                    playIconSize = 36.dp,
                    spacing = 2.dp,
                    modifier = Modifier.width(132.dp),
                )
            }
            DesktopLensButton(
                icon = MetrolistIcons.AutoMirrored.Filled.OpenInNew,
                label = stringResource(Res.string.tray_show_window),
                color = Color.White,
                iconSize = 20.dp,
                onClick = ComposeTrayManager::showWindow,
            )
        }
        if (height >= VolumeMinimumHeight) {
            MiniplayerVolume(
                iconTint = Color.White,
                sliderColors = SliderDefaults.colors(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
        }
    }
}

private val MetadataMinimumHeight = 120.dp
private val ProgressMinimumHeight = 112.dp
private val VolumeMinimumHeight = 156.dp
private val LyricsMinimumHeight = 230.dp
