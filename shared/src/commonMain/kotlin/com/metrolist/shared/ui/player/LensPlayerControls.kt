package com.metrolist.shared.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.mute
import com.metrolist.shared.generated.resources.player_play_on
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.switch_to_audio
import com.metrolist.shared.generated.resources.switch_to_video
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.generated.resources.unmute
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.ui.components.controls.LoadingIndicator
import com.metrolist.shared.ui.components.controls.lensPress
import com.metrolist.shared.ui.components.controls.rememberLensPress
import com.metrolist.shared.ui.components.sliders.FillBar
import com.metrolist.shared.ui.design.lens.lensGlass
import com.metrolist.shared.ui.design.lens.lensHighlight
import com.metrolist.shared.ui.design.lens.lensHighlightItem
import com.metrolist.shared.ui.design.lens.rememberLensHighlight
import com.metrolist.shared.ui.haptics.HapticEvent
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.LensPlayerIcons
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus
import com.metrolist.shared.ui.theme.rememberReducedMotion
import com.metrolist.shared.ui.utils.excludeBackGesture
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

/** The volume that the device's own buttons change, as opposed to the gain the app applies to its audio. */
@Stable
interface DeviceVolume {
    /** From 0 to 1. */
    val level: Float

    fun changeLevel(level: Float)
}

internal val PlayerType.playIcon: ImageVector
    get() = if (this == PlayerType.LENS) LensPlayerIcons.Play else MetrolistIcons.Rounded.PlayArrow

internal val PlayerType.pauseIcon: ImageVector
    get() = if (this == PlayerType.LENS) LensPlayerIcons.Pause else MetrolistIcons.Rounded.Pause

val PlayerType.previousIcon: ImageVector
    get() = if (this == PlayerType.LENS) LensPlayerIcons.Previous else MetrolistIcons.Rounded.SkipPrevious

val PlayerType.nextIcon: ImageVector
    get() = if (this == PlayerType.LENS) LensPlayerIcons.Next else MetrolistIcons.Rounded.SkipNext

/** The volume bar with the space above it. */
internal val LensVolumeHeight = 72.dp

/** Changes the volume of the device the music plays on. */
@Composable
internal fun LensVolume(
    playerVolume: Float,
    onPlayerVolumeChange: (Float) -> Unit,
    playsOnOtherDevice: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val platform = LocalPlayerPlatform.current
    // iOS hides its own volume display while this is held, so a collapsed player lets it go.
    val deviceVolume = if (!playsOnOtherDevice && LocalPlayerContentActive.current) platform.rememberDeviceVolume() else null
    LensVolumeBar(
        volume = deviceVolume?.level ?: playerVolume,
        onVolumeChange = { level -> deviceVolume?.changeLevel(level) ?: onPlayerVolumeChange(level) },
        color = color,
        modifier = modifier,
    )
}

/** With [onToggleMute] the icon is a button that silences the music and brings it back. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LensVolumeBar(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
    onToggleMute: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val dragged by interactionSource.collectIsDraggedAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val touched = dragged || pressed
    // Devices round the volume to a few steps. The bar stays where the finger left it until the volume changes again.
    var chosen by remember { mutableStateOf<Float?>(null) }
    var changing by remember { mutableStateOf(false) }
    // A tap starts and ends a change at once, so the releases are counted.
    var releases by remember { mutableIntStateOf(0) }
    val currentVolume by rememberUpdatedState(volume)
    LaunchedEffect(volume) { if (!changing) chosen = null }
    // The system can refuse or limit a change, for example to protect hearing. iOS reports the new volume a moment later.
    LaunchedEffect(releases) {
        delay(500.milliseconds)
        if (changing) return@LaunchedEffect
        if (abs((chosen ?: return@LaunchedEffect) - currentVolume) > ROUNDING_TOLERANCE) chosen = null
    }
    val sliderState = rememberSliderState(value = volume.coerceIn(0f, 1f))
    LaunchedEffect(sliderState) {
        snapshotFlow { chosen ?: currentVolume }.collect { sliderState.value = it.coerceIn(0f, 1f) }
    }
    val iconColor by animateColorAsState(if (touched) color else color.copy(alpha = color.alpha * 0.9f), label = "volumeIcon")
    val label = stringResource(Res.string.volume)
    val reducedMotion = rememberReducedMotion()
    // The bar fills from left to right like the seek bar above it.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (onToggleMute == null) {
                Icon(
                    imageVector = LensPlayerIcons.Volume,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                IconButton(
                    onClick = onToggleMute,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector =
                            if (volume > 0f) {
                                LensPlayerIcons.Volume
                            } else {
                                MetrolistIcons.AutoMirrored.Filled.VolumeOff
                            },
                        contentDescription = stringResource(if (volume > 0f) Res.string.mute else Res.string.unmute),
                        tint = iconColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Slider(
                state = sliderState,
                onValueChange = {
                    changing = true
                    chosen = it
                    onVolumeChange(it)
                },
                onValueChangeFinished = {
                    changing = false
                    releases++
                },
                interactionSource = interactionSource,
                thumb = { Spacer(Modifier.size(0.dp)) },
                track = { state -> FillBar(fraction = { state.value }, color = color, touched = touched, animate = !reducedMotion) },
                modifier =
                    Modifier
                        .weight(1f)
                        .excludeBackGesture()
                        .retainPlaybackKeyFocus()
                        .then(if (focused) Modifier.border(1.dp, color) else Modifier)
                        .semantics { contentDescription = label },
            )
        }
    }
}

// More than half a step on phones, whose music volume has 15 steps or more.
private const val ROUNDING_TOLERANCE = 0.05f

/** The star and the menu beside the song title. */
@Composable
fun LensTitleActions(
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    // The touch targets reach past their icons, which line up with the seek bar below.
    Row(modifier = modifier.offset(x = 10.dp)) {
        LensIconButton(
            icon = if (isLiked) LensPlayerIcons.StarFilled else LensPlayerIcons.Star,
            label = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
            color = color,
            contentAlpha = 1f,
            iconSize = 27.dp,
            onClick = onToggleLike,
        )
        LensMenuButton(onClick = onShowPlayerMenu, color = color)
    }
}

@Composable
internal fun LensMenuButton(
    onClick: () -> Unit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberMetrolistHaptics()
    LensIconButton(
        icon = MetrolistIcons.Default.MoreHoriz,
        label = stringResource(Res.string.more_options),
        color = color,
        contentAlpha = 1f,
        onClick = {
            haptics.perform(HapticEvent.PRESS)
            onClick()
        },
        modifier = modifier.navigationPopupSource(),
    )
}

/**
 * Buttons that cannot work on this device are left out by passing null. Tablets hold the buttons for listening with others
 * and the ones for this song at opposite corners.
 */
@Composable
internal fun LensBottomRow(
    isLyricsVisible: Boolean,
    onToggleLyrics: () -> Unit,
    onOpenSound: () -> Unit,
    onOpenOutputs: (() -> Unit)?,
    isPlayingElsewhere: Boolean,
    onOpenJam: () -> Unit,
    onOpenQueue: () -> Unit,
    color: Color,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    isQueueVisible: Boolean = false,
    atCorners: Boolean = false,
) {
    val haptics = rememberMetrolistHaptics()

    fun press(action: () -> Unit): () -> Unit =
        {
            haptics.perform(HapticEvent.PRESS)
            action()
        }
    val lyrics: @Composable () -> Unit = {
        LensIconButton(
            icon = LensPlayerIcons.Lyrics,
            label = stringResource(Res.string.lyrics),
            color = color,
            selected = isLyricsVisible,
            onClick = {
                haptics.toggle(!isLyricsVisible)
                onToggleLyrics()
            },
        )
    }
    val sound: @Composable () -> Unit = {
        LensIconButton(
            icon = LensPlayerIcons.Sound,
            label = stringResource(Res.string.equalizer),
            color = color,
            onClick = press(onOpenSound),
        )
    }
    val outputs: @Composable () -> Unit = {
        if (onOpenOutputs != null) {
            LensIconButton(
                icon = LensPlayerIcons.PlayOn,
                label = stringResource(Res.string.player_play_on),
                color = color,
                selected = isPlayingElsewhere,
                onClick = press(onOpenOutputs),
            )
        }
    }
    val jam: @Composable () -> Unit = {
        LensIconButton(
            icon = LensPlayerIcons.People,
            label = stringResource(Res.string.jam_title),
            color = color,
            onClick = press(onOpenJam),
        )
    }
    val queue: @Composable () -> Unit = {
        LensIconButton(
            icon = LensPlayerIcons.Queue,
            label = stringResource(Res.string.queue),
            color = color,
            selected = isQueueVisible,
            onClick = press(onOpenQueue),
        )
    }
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(contentPadding),
        horizontalArrangement = if (atCorners) Arrangement.spacedBy(8.dp) else Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (atCorners) {
            outputs()
            jam()
            Spacer(Modifier.weight(1f))
            lyrics()
            sound()
            queue()
        } else {
            lyrics()
            sound()
            outputs()
            jam()
            queue()
        }
    }
}

/** A round button over the lyrics, in the style of the microphone button beside it. */
@Composable
internal fun LensLyricsButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(shape = CircleShape),
        modifier =
            modifier
                .size(48.dp)
                .background(color.copy(alpha = color.alpha * 0.26f), CircleShape)
                .focusedPlayerBorder(CircleShape, color = color),
    ) {
        Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(24.dp))
    }
}

/** A round glass button over the cover. It swells and lights up under a finger. */
@Composable
internal fun LensGlassButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val press = rememberLensPress(interactionSource)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(44.dp)
                .lensPress(interactionSource, pressedScale = GLASS_PRESSED_SCALE, press = press)
                .lensGlass(
                    shape = CircleShape,
                    tint = if (selected) color.copy(alpha = 0.85f) else Color.Unspecified,
                    dark = color.luminance() > 0.5f,
                    light = { press.value },
                ).focusedPlayerBorder(CircleShape, color = color)
                .clip(CircleShape)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint =
                if (!selected) {
                    color
                } else if (color.luminance() > 0.5f) {
                    Color.Black
                } else {
                    Color.White
                },
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Measured on Apple's glass button, which grows by about a tenth. */
private const val GLASS_PRESSED_SCALE = 1.1f

/** Chooses between the song and its video. One lighter drop moves between the two. */
@Composable
internal fun LensVideoSwitch(
    isVideoActive: Boolean,
    isResolving: Boolean,
    color: Color,
    onVideoChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val video = rememberUpdatedState(isVideoActive)
    val highlight = rememberLensHighlight { video.value }
    Row(
        modifier =
            modifier
                .height(44.dp)
                .lensGlass(CircleShape, dark = color.luminance() > 0.5f)
                .padding(4.dp)
                .selectableGroup()
                .lensHighlight(highlight, color.copy(alpha = 0.24f)),
    ) {
        listOf(false, true).forEach { option ->
            val selected = option == isVideoActive
            Box(
                contentAlignment = Alignment.Center,
                modifier =
                    Modifier
                        .width(50.dp)
                        .fillMaxHeight()
                        .lensHighlightItem(highlight, option)
                        .focusedPlayerBorder(CircleShape, color = color)
                        .clip(CircleShape)
                        .selectable(
                            selected = selected,
                            enabled = !isResolving,
                            role = Role.Tab,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { if (!selected) onVideoChange(option) },
                        ),
            ) {
                // The new choice takes effect once the other version has been found.
                if (isResolving && !selected && LocalPlayerContentActive.current) {
                    LoadingIndicator(Modifier.size(18.dp), color = color)
                } else {
                    Icon(
                        imageVector =
                            when {
                                option && selected -> MetrolistIcons.Filled.SmartDisplay
                                option -> MetrolistIcons.Outlined.SmartDisplay
                                selected -> MetrolistIcons.Filled.Headphones
                                else -> MetrolistIcons.Outlined.Headphones
                            },
                        contentDescription = stringResource(if (option) Res.string.switch_to_video else Res.string.switch_to_audio),
                        tint = color,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun LensIconButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    contentAlpha: Float = 0.9f,
    circleSize: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    interactionSource: MutableInteractionSource? = null,
) {
    val isSelected = selected == true
    val container by animateColorAsState(
        color.copy(alpha = if (isSelected) 0.92f else 0f),
        label = "lensButtonContainer",
    )
    val content by animateColorAsState(
        when {
            isSelected -> if (color.luminance() > 0.5f) Color.Black else Color.White
            else -> color.copy(alpha = contentAlpha)
        },
        label = "lensButtonContent",
    )
    IconButton(
        onClick = onClick,
        shapes = IconButtonDefaults.shapes(shape = CircleShape),
        colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Transparent, contentColor = content),
        interactionSource = interactionSource,
        modifier =
            modifier
                .size(48.dp)
                .focusedPlayerBorder(CircleShape, color = color)
                .then(if (selected != null) Modifier.semantics { this.selected = selected } else Modifier)
                .drawBehind { drawCircle(container, radius = circleSize.toPx() / 2) },
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(iconSize))
    }
}
