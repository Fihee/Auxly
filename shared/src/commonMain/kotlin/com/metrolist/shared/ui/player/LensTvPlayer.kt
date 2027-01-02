package com.metrolist.shared.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.metrolist.shared.cast.CastState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.album_art
import com.metrolist.shared.generated.resources.edit
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.generated.resources.karaoke
import com.metrolist.shared.generated.resources.karaoke_vocal_level
import com.metrolist.shared.generated.resources.karaoke_vocal_level_value
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.percent_symbol
import com.metrolist.shared.generated.resources.phone_mic
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.switch_to_audio
import com.metrolist.shared.generated.resources.switch_to_video
import com.metrolist.shared.generated.resources.unknown
import com.metrolist.shared.generated.resources.unknown_artist
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.karaoke.Karaoke
import com.metrolist.shared.karaoke.mic.PhoneMic
import com.metrolist.shared.karaoke.mic.PhoneMicWindow
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.playback.LocalPlayerSession
import com.metrolist.shared.settings.PlayerType
import com.metrolist.shared.ui.components.CrossfadeArtwork
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.lyrics.LyricsOffsetEditor
import com.metrolist.shared.ui.components.repeatContentDescription
import com.metrolist.shared.ui.design.lens.LensTvFocus
import com.metrolist.shared.ui.design.lens.drawGlassRim
import com.metrolist.shared.ui.design.lens.lensTvFocus
import com.metrolist.shared.ui.haptics.rememberMetrolistHaptics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.navigation.navigationPopupSource
import com.metrolist.shared.ui.theme.resizeMotion
import com.metrolist.shared.ui.tv.requestFocusWhenReady
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val CONTROLS_TIMEOUT_MS = 7_000L

/** TVs may cut off the outer edge of the picture. */
private val SafeHorizontalPadding = 48.dp
private val SafeVerticalPadding = 27.dp
private val PaneGap = 40.dp
private val CoverGap = 16.dp
private val MinSmallCover = 96.dp
private val TvButtonSize = 48.dp
private val TvButtonIconSize = 26.dp
private const val LYRICS_MODE_INFO_FRACTION = 0.4f

/**
 * The Lens player for a remote. While music plays the buttons go away: Left and Right change the song, and any other
 * direction or OK brings the buttons back.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LensTvPlayer(
    viewModel: PlayerViewModel,
    uiState: PlayerViewModel.PlayerUiState,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    color: Color,
    artworkOverlay: @Composable (Modifier) -> Unit,
    crossfadeNextArtworkUrl: String?,
    artworkCrossfadeProgress: () -> Float,
    mixing: Boolean,
    artworkFillsScreen: Boolean,
    showVideoSurface: Boolean,
    prepareVideoSurface: Boolean,
    onToggleFullscreen: (() -> Unit)?,
    showVideoButton: Boolean,
    isVideoModeActive: Boolean,
    isVideoModeResolving: Boolean,
    showLyricsOffsetEditor: Boolean,
    onLyricsOffsetChange: (Int) -> Unit,
    onDoneLyricsOffset: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenJam: () -> Unit,
    onEditQueue: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    onShowPlayerMenu: () -> Unit,
    canControlPlayback: Boolean,
    castState: CastState,
    backHandlerEnabled: Boolean,
    playPauseFocusRequester: FocusRequester,
) {
    val platform = LocalPlayerPlatform.current
    val transport = rememberPlayerTransport(viewModel, rememberMetrolistHaptics())
    val contentActive = LocalPlayerContentActive.current
    val showLyrics = uiState.isLyricsVisible
    val queueButtonFocusRequester = remember { FocusRequester() }
    var showQueue by remember { mutableStateOf(false) }
    var restoreQueueButton by remember { mutableStateOf(false) }
    var controlsShown by remember { mutableStateOf(true) }
    var keyPresses by remember { mutableIntStateOf(0) }
    var hasFocus by remember { mutableStateOf(false) }
    var lyricsHadFocus by remember { mutableStateOf(false) }
    // The key that did something while the buttons were hidden. Its repeats and release must not reach the buttons.
    var handledKey by remember { mutableStateOf<Key?>(null) }

    val controlsMayHide =
        isPlaying && contentActive && hasFocus && !showQueue && !showLyricsOffsetEditor && !platform.isTouchExplorationEnabled()
    LaunchedEffect(controlsMayHide, keyPresses) {
        if (!controlsMayHide) {
            controlsShown = true
            return@LaunchedEffect
        }
        if (!controlsShown) return@LaunchedEffect
        delay(CONTROLS_TIMEOUT_MS)
        // The buttons keep the focus while hidden, so the remote never loses its place.
        playPauseFocusRequester.requestFocus()
        controlsShown = false
    }
    LaunchedEffect(contentActive) { if (!contentActive) showQueue = false }
    // Lyrics never fill the whole screen here, and that state would take the play button away.
    LaunchedEffect(uiState.isLyricsExpanded) { if (uiState.isLyricsExpanded) viewModel.setLyricsExpanded(false) }
    LaunchedEffect(showQueue) {
        if (showQueue) {
            restoreQueueButton = true
        } else if (restoreQueueButton) {
            restoreQueueButton = false
            if (contentActive) queueButtonFocusRequester.requestFocusWhenReady()
        }
    }
    // A focused line takes the focus with it when the lyrics close or change.
    LaunchedEffect(showLyrics, uiState.lyrics) {
        if (!lyricsHadFocus) return@LaunchedEffect
        withFrameNanos { }
        if (contentActive && !showQueue && (!showLyrics || !hasFocus)) playPauseFocusRequester.requestFocusWhenReady()
    }

    fun handleKey(event: KeyEvent): Boolean {
        if (event.key == handledKey) {
            if (event.type == KeyEventType.KeyUp) handledKey = null
            return true
        }
        if (event.type != KeyEventType.KeyDown) return false
        keyPresses++
        if (controlsShown) return false
        when (event.key) {
            Key.DirectionLeft -> if (canControlPlayback) transport.skipPrevious()
            Key.DirectionRight -> if (canControlPlayback) transport.skipNext()
            Key.DirectionUp, Key.DirectionDown, Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> controlsShown = true
            else -> return false
        }
        handledKey = event.key
        return true
    }

    NavigationBackHandler(enabled = backHandlerEnabled && !showLyricsOffsetEditor && (showQueue || showLyrics)) {
        if (showQueue) showQueue = false else viewModel.setLyricsVisible(false)
    }

    val controlsAlpha by animateFloatAsState(if (controlsShown) 1f else 0f, MaterialTheme.motionScheme.defaultEffectsSpec())
    val playerAlpha by animateFloatAsState(if (showQueue) 0f else 1f, MaterialTheme.motionScheme.defaultEffectsSpec())
    // Keep these readable over a cover that fills the screen.
    val showScrim = artworkFillsScreen && !showLyrics

    Box(
        Modifier
            .fillMaxSize()
            .onFocusChanged { hasFocus = it.hasFocus }
            .onPreviewKeyEvent(::handleKey)
            .drawBehind { if (showScrim) drawInfoScrim(layoutDirection) }
            .padding(horizontal = SafeHorizontalPadding, vertical = SafeVerticalPadding),
    ) {
        LensTvPanes(
            showLyrics = showLyrics,
            controlsProgress = { controlsAlpha },
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = playerAlpha }
                    .focusProperties { onEnter = { if (showQueue) cancelFocusChange() } }
                    .focusGroup(),
            cover = {
                if (!artworkFillsScreen || showLyrics) {
                    val coverShape = RoundedCornerShape(PlayerArtworkCornerRadius)
                    if (showLyrics || !showVideoSurface) {
                        CrossfadeArtwork(
                            currentUrl = currentSong?.displayThumbnail,
                            nextUrl = crossfadeNextArtworkUrl,
                            progress = artworkCrossfadeProgress,
                            contentDescription = stringResource(Res.string.album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(coverShape),
                            animate = contentActive,
                            mix = mixing,
                        )
                        artworkOverlay(Modifier.fillMaxSize().clip(coverShape))
                    }
                }
                if (!showLyrics && (showVideoSurface || prepareVideoSurface)) {
                    platform.MusicVideoSurface(
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = PlayerArtworkCornerRadius,
                        fillContainer = true,
                        showControls = showVideoSurface,
                        showPlaceholder = showVideoSurface,
                        onFullscreenClick = onToggleFullscreen,
                    )
                }
            },
            info = { onControlsHeightChange ->
                LensTvInfo(
                    viewModel = viewModel,
                    uiState = uiState,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    duration = duration,
                    isLiked = isLiked,
                    color = color,
                    transport = transport,
                    canControlPlayback = canControlPlayback,
                    isCasting = castState.isConnected,
                    controlsAlpha = { controlsAlpha },
                    onControlsHeightChange = onControlsHeightChange,
                    onToggleLike = onToggleLike,
                    onOpenQueue = { showQueue = true },
                    onOpenJam = onOpenJam,
                    showVideoButton = showVideoButton,
                    isVideoModeActive = isVideoModeActive,
                    isVideoModeResolving = isVideoModeResolving,
                    onShowMenu = if (showLyrics) onShowLyricsMenu else onShowPlayerMenu,
                    playPauseFocusRequester = playPauseFocusRequester,
                    queueButtonFocusRequester = queueButtonFocusRequester,
                    modifier = Modifier.onFocusChanged { if (it.hasFocus) lyricsHadFocus = false },
                )
            },
            lyrics = {
                AnimatedVisibility(visible = showLyrics, enter = fadeIn(), exit = fadeOut()) {
                    Column(Modifier.fillMaxSize().onFocusChanged { if (it.hasFocus) lyricsHadFocus = true }) {
                        // The list is taller than what shows of it, so the default would leave a focused line out of view.
                        CompositionLocalProvider(LocalBringIntoViewSpec provides CenterFocused) {
                            LyricsViewWithPosition(
                                viewModel = viewModel,
                                lyrics = uiState.lyrics,
                                songwriters = uiState.lyricsSongwriters,
                                agents = uiState.lyricsAgents,
                                provider = uiState.lyricsProvider,
                                timingOffsetMs = uiState.lyricsOffsetMs,
                                onSeek = viewModel::seekToPosition,
                                isLoading = uiState.isLyricsLoading,
                                textColor = color,
                                isCasting = castState.isConnected,
                                isBuffering = castState.isBuffering,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        AnimatedVisibility(
                            visible = showLyricsOffsetEditor,
                            enter = expandVertically(resizeMotion()) + fadeIn(),
                            exit = shrinkVertically(resizeMotion()) + fadeOut(),
                        ) {
                            LyricsOffsetEditor(
                                offsetMs = uiState.lyricsOffsetMs,
                                onOffsetChange = onLyricsOffsetChange,
                                onDone = onDoneLyricsOffset,
                                contentColor = color,
                            )
                        }
                    }
                }
            },
        )
    }
    AnimatedVisibility(visible = showQueue, enter = fadeIn(), exit = fadeOut()) {
        LensTvQueue(
            uiState = uiState,
            color = color,
            canControlPlayback = canControlPlayback,
            onPlay = { entryKey ->
                viewModel.playQueueEntry(entryKey)
                showQueue = false
            },
            onEditQueue = {
                restoreQueueButton = false
                showQueue = false
                onEditQueue()
            },
        )
    }
}

private fun DrawScope.drawInfoScrim(direction: LayoutDirection) {
    val start = if (direction == LayoutDirection.Ltr) 0f else size.width
    drawRect(
        Brush.horizontalGradient(
            0.3f to Color.Transparent,
            0.6f to Color.Black.copy(alpha = 0.55f),
            1f to Color.Black.copy(alpha = 0.7f),
            startX = start,
            endX = size.width - start,
        ),
    )
}

/**
 * Puts the song beside a big cover, or under a small one when lyrics show. Both stay composed, so the focused button
 * survives the change, and the song sits in the middle while its buttons are hidden.
 */
@Composable
private fun LensTvPanes(
    showLyrics: Boolean,
    controlsProgress: () -> Float,
    cover: @Composable () -> Unit,
    info: @Composable (onControlsHeightChange: (Int) -> Unit) -> Unit,
    lyrics: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lyricsProgress by animateFloatAsState(if (showLyrics) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec())
    var controlsHeight by remember { mutableIntStateOf(0) }
    Layout(
        modifier = modifier,
        content = {
            Box { cover() }
            Box { info { controlsHeight = it } }
            Box { lyrics() }
        },
    ) { (coverMeasurable, infoMeasurable, lyricsMeasurable), constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val paneGap = PaneGap.roundToPx()
        val coverGap = CoverGap.roundToPx()
        val bigCover = minOf(height, (width - paneGap) * 47 / 100)
        val lyricsModeInfoWidth = (width * LYRICS_MODE_INFO_FRACTION).toInt()
        val infoWidth = if (showLyrics) lyricsModeInfoWidth else width - bigCover - paneGap
        val coverPlaceable = coverMeasurable.measure(Constraints.fixed(bigCover, bigCover))
        val infoPlaceable = infoMeasurable.measure(Constraints(minWidth = infoWidth, maxWidth = infoWidth, maxHeight = height))
        val lyricsX = lyricsModeInfoWidth + paneGap
        val lyricsPlaceable = lyricsMeasurable.measure(Constraints.fixed(width - lyricsX, height))
        val smallCover =
            (height - infoPlaceable.height - coverGap).coerceIn(MinSmallCover.roundToPx(), maxOf(bigCover, MinSmallCover.roundToPx()))
        layout(width, height) {
            val progress = lyricsProgress
            val hiddenShift = (1f - controlsProgress()) * controlsHeight / 2f
            val smallTop = (height - smallCover - coverGap - infoPlaceable.height) / 2f
            val coverScale = lerp(1f, smallCover.toFloat() / bigCover, progress)
            // The cover scales around its center, which spares the artwork a new layout on every frame.
            val coverX = lerp(0f, (smallCover - bigCover) / 2f, progress)
            val coverY = lerp((height - bigCover) / 2f, smallTop + (smallCover - bigCover) / 2f, progress)
            coverPlaceable.placeRelativeWithLayer(coverX.toInt(), coverY.toInt()) {
                scaleX = coverScale
                scaleY = coverScale
                translationY = hiddenShift * progress
            }
            val infoX = lerp((bigCover + paneGap).toFloat(), 0f, progress)
            val infoY = lerp((height - infoPlaceable.height) / 2f, smallTop + smallCover + coverGap, progress)
            infoPlaceable.placeRelativeWithLayer(infoX.toInt(), infoY.toInt()) { translationY = hiddenShift }
            lyricsPlaceable.placeRelative(lyricsX, 0)
        }
    }
}

@Composable
private fun LensTvInfo(
    viewModel: PlayerViewModel,
    uiState: PlayerViewModel.PlayerUiState,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    duration: Long,
    isLiked: Boolean,
    color: Color,
    transport: PlayerTransport,
    canControlPlayback: Boolean,
    isCasting: Boolean,
    controlsAlpha: () -> Float,
    onControlsHeightChange: (Int) -> Unit,
    onToggleLike: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenJam: () -> Unit,
    showVideoButton: Boolean,
    isVideoModeActive: Boolean,
    isVideoModeResolving: Boolean,
    onShowMenu: () -> Unit,
    playPauseFocusRequester: FocusRequester,
    queueButtonFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val session = LocalPlayerSession.current
    val showLyrics = uiState.isLyricsVisible
    val karaokeButtonFocusRequester = remember { FocusRequester() }
    val phoneMic by PhoneMic.state.collectAsState()
    val showKaraoke = !isCasting && !LocalPlayerPlatform.current.isDeviceConnectActive()
    val isLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive()
    var focusedLabel by remember { mutableStateOf<String?>(null) }
    val onFocusLabel: (String, Boolean) -> Unit = { label, focused ->
        if (focused) {
            focusedLabel = label
        } else if (focusedLabel == label) {
            focusedLabel = null
        }
    }

    Column(modifier) {
        Text(
            text = currentSong?.title ?: stringResource(Res.string.unknown),
            style = if (showLyrics) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = if (showLyrics) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text =
                currentSong?.artists?.joinToString { it.name }?.takeIf(String::isNotBlank)
                    ?: stringResource(Res.string.unknown_artist),
            style = if (showLyrics) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
            color = color.copy(alpha = color.alpha * 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        Column(
            Modifier
                .padding(top = if (showLyrics) 4.dp else 12.dp)
                // From a wide bar, Down would go to whichever button is nearest. There is nothing above it.
                .onPreviewKeyEvent { event ->
                    when (event.key) {
                        Key.DirectionDown -> {
                            if (event.type == KeyEventType.KeyDown) playPauseFocusRequester.requestFocus()
                            true
                        }

                        Key.DirectionUp -> {
                            true
                        }

                        else -> {
                            false
                        }
                    }
                },
        ) {
            PlayerProgressSlider(
                viewModel = viewModel,
                duration = duration,
                isPlaying = isPlaying,
                textBackgroundColor = color,
                canSeek = canControlPlayback,
                isCasting = isCasting,
                songId = currentSong?.id,
                timerTextStyle = MaterialTheme.typography.labelLarge,
                isLive = uiState.isLive,
            )
        }
        Column(
            Modifier
                .onSizeChanged { onControlsHeightChange(it.height) }
                .graphicsLayer { alpha = controlsAlpha() }
                .padding(top = 8.dp)
                // Lines the first icon, not its invisible circle, up with the text above.
                .offset(x = (TvButtonIconSize - TvButtonSize) / 2),
        ) {
            if (canControlPlayback) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.focusGroup(),
                ) {
                    if (!showLyrics) {
                        LensTvButton(
                            icon = MetrolistIcons.Rounded.Shuffle,
                            label = stringResource(Res.string.shuffle),
                            color = color,
                            selected = uiState.isShuffleOn,
                            onFocusLabel = onFocusLabel,
                            onClick = viewModel::toggleShuffle,
                        )
                    }
                    LensTvButton(
                        icon = PlayerType.LENS.previousIcon,
                        label = stringResource(Res.string.previous),
                        color = color,
                        size = 56.dp,
                        iconSize = 36.dp,
                        onFocusLabel = onFocusLabel,
                        onLongClick = transport::skipToPreviousTrack,
                        onClick = transport::skipPrevious,
                    )
                    LensTvButton(
                        icon = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        label = stringResource(if (isPlaying) Res.string.pause else Res.string.play),
                        color = color,
                        size = 68.dp,
                        iconSize = 48.dp,
                        loading = isLoading && LocalPlayerContentActive.current,
                        onFocusLabel = onFocusLabel,
                        onClick = transport::togglePlay,
                        modifier = Modifier.focusRequester(playPauseFocusRequester),
                    )
                    LensTvButton(
                        icon = PlayerType.LENS.nextIcon,
                        label = stringResource(Res.string.next),
                        color = color,
                        size = 56.dp,
                        iconSize = 36.dp,
                        onFocusLabel = onFocusLabel,
                        onLongClick = transport::skipToNextTrack,
                        onClick = transport::skipNext,
                    )
                    if (!showLyrics) {
                        val repeatMode =
                            when (uiState.repeatMode) {
                                1 -> RepeatMode.ONE
                                2 -> RepeatMode.ALL
                                else -> RepeatMode.OFF
                            }
                        LensTvButton(
                            icon = if (repeatMode == RepeatMode.ONE) MetrolistIcons.Rounded.RepeatOne else MetrolistIcons.Rounded.Repeat,
                            label = repeatContentDescription(repeatMode),
                            color = color,
                            selected = repeatMode != RepeatMode.OFF,
                            onFocusLabel = onFocusLabel,
                            onClick = viewModel::toggleRepeat,
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(top = 8.dp).focusGroup(),
            ) {
                LensTvButton(
                    icon = if (isLiked) MetrolistIcons.Filled.Star else MetrolistIcons.Outlined.Star,
                    label = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                    color = color,
                    onFocusLabel = onFocusLabel,
                    onClick = onToggleLike,
                    // Someone who cannot control playback has no play button to start from.
                    modifier = if (canControlPlayback) Modifier else Modifier.focusRequester(playPauseFocusRequester),
                )
                LensTvButton(
                    icon = MetrolistIcons.Outlined.Lyrics,
                    label = stringResource(Res.string.lyrics),
                    color = color,
                    selected = showLyrics,
                    onFocusLabel = onFocusLabel,
                    onClick = { viewModel.setLyricsVisible(!showLyrics) },
                )
                if (showKaraoke) {
                    LensTvButton(
                        icon = SingerMicrophone,
                        label = stringResource(Res.string.karaoke),
                        color = color,
                        selected = Karaoke.enabled,
                        loading = Karaoke.enabled && Karaoke.isPreparing && LocalPlayerContentActive.current,
                        onFocusLabel = onFocusLabel,
                        onClick = {
                            Karaoke.enabled = !Karaoke.enabled
                            if (Karaoke.enabled) viewModel.setLyricsVisible(true)
                        },
                        modifier = Modifier.focusRequester(karaokeButtonFocusRequester),
                    )
                }
                if (showKaraoke && Karaoke.enabled) {
                    LensTvButton(
                        icon = MetrolistIcons.Outlined.PhoneMic,
                        label = stringResource(Res.string.phone_mic),
                        color = color,
                        selected = phoneMic.connectedTo != null,
                        onFocusLabel = onFocusLabel,
                        onClick = PhoneMicWindow::open,
                    )
                }
                LensTvButton(
                    icon = MetrolistIcons.AutoMirrored.Filled.QueueMusic,
                    label = stringResource(Res.string.queue),
                    color = color,
                    onFocusLabel = onFocusLabel,
                    onClick = onOpenQueue,
                    modifier = Modifier.focusRequester(queueButtonFocusRequester),
                )
                if (!showLyrics) {
                    LensTvButton(
                        icon = MetrolistIcons.Outlined.Group,
                        label = stringResource(Res.string.jam_title),
                        color = color,
                        onFocusLabel = onFocusLabel,
                        onClick = onOpenJam,
                    )
                }
                if (showVideoButton && !showLyrics) {
                    LensTvButton(
                        icon = if (isVideoModeActive) MetrolistIcons.Outlined.Headphones else MetrolistIcons.Outlined.SmartDisplay,
                        label = stringResource(if (isVideoModeActive) Res.string.switch_to_audio else Res.string.switch_to_video),
                        color = color,
                        loading = isVideoModeResolving && LocalPlayerContentActive.current,
                        onFocusLabel = onFocusLabel,
                        // A repeated request while the switch resolves would cancel and restart it.
                        onClick = { if (!isVideoModeResolving) session?.setVideoMode(!isVideoModeActive) },
                    )
                }
                LensTvButton(
                    icon = MetrolistIcons.Default.MoreHoriz,
                    label = stringResource(Res.string.more_options),
                    color = color,
                    onFocusLabel = onFocusLabel,
                    onClick = onShowMenu,
                    modifier = Modifier.navigationPopupSource(),
                )
            }
            AnimatedVisibility(
                visible = showKaraoke && Karaoke.enabled,
                enter = expandVertically(resizeMotion()) + fadeIn(),
                exit = shrinkVertically(resizeMotion()) + fadeOut(),
            ) {
                LensTvVocalLevel(
                    color = color,
                    onFocusLabel = onFocusLabel,
                    modifier =
                        Modifier
                            .padding(start = (TvButtonSize - TvButtonIconSize) / 2, top = 10.dp)
                            .focusProperties { up = karaokeButtonFocusRequester },
                )
            }
            // Icons alone are hard to tell apart from a couch.
            Text(
                text = focusedLabel.orEmpty(),
                style = MaterialTheme.typography.labelLarge,
                color = color.copy(alpha = color.alpha * 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = (TvButtonSize - TvButtonIconSize) / 2, top = 8.dp).heightIn(min = 20.dp),
            )
        }
    }
}

/** How loud the singer stays during karaoke. Left and Right change it while it is focused. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LensTvVocalLevel(
    color: Color,
    onFocusLabel: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(Res.string.karaoke_vocal_level)
    val level = Karaoke.vocalLevel
    val levelText =
        stringResource(
            Res.string.karaoke_vocal_level_value,
            (level * 100).roundToInt(),
            stringResource(Res.string.percent_symbol),
        )
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var focused by remember { mutableStateOf(false) }
    val barHeight by animateDpAsState(if (focused) 18.dp else 8.dp, MaterialTheme.motionScheme.fastSpatialSpec())
    val barAlpha by animateFloatAsState(if (focused) 1f else 0.72f, MaterialTheme.motionScheme.fastEffectsSpec())

    fun step(steps: Int) {
        Karaoke.vocalLevel = ((Karaoke.vocalLevel * LEVEL_STEPS).roundToInt() + steps) / LEVEL_STEPS
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .height(28.dp)
                .onFocusChanged {
                    if (focused != it.isFocused) {
                        focused = it.isFocused
                        onFocusLabel(label, focused)
                    }
                }.onKeyEvent { event ->
                    val direction =
                        when (event.key) {
                            Key.DirectionLeft -> -1
                            Key.DirectionRight -> 1
                            else -> return@onKeyEvent false
                        }
                    if (event.type == KeyEventType.KeyDown) step(if (rtl) -direction else direction)
                    true
                }.focusable()
                .semantics(mergeDescendants = true) {
                    contentDescription = label
                    stateDescription = levelText
                    progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f, LEVEL_STEPS.toInt() - 1)
                    setProgress { target ->
                        Karaoke.vocalLevel = (target * LEVEL_STEPS).roundToInt() / LEVEL_STEPS
                        true
                    }
                },
    ) {
        Icon(SingerMicrophone, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Box(
            Modifier
                .weight(1f)
                .height(barHeight)
                .clip(CircleShape)
                .drawBehind {
                    drawRect(color.copy(alpha = color.alpha * 0.28f))
                    val filled = size.width * level
                    drawRect(
                        color = color.copy(alpha = color.alpha * barAlpha),
                        topLeft = Offset(if (rtl) size.width - filled else 0f, 0f),
                        size = Size(filled, size.height),
                    )
                },
        )
        Text(
            text = levelText,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.width(44.dp).clearAndSetSemantics { },
        )
    }
}

/** A round button that fills with [color] while focused. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LensTvButton(
    icon: ImageVector,
    label: String,
    color: Color,
    onFocusLabel: (String, Boolean) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    loading: Boolean = false,
    size: Dp = TvButtonSize,
    iconSize: Dp = TvButtonIconSize,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(focused, label) { if (focused) onFocusLabel(label, true) }
    val inverse = if (color.luminance() > 0.5f) Color.Black else Color.White
    val container by animateColorAsState(
        when {
            focused -> color
            selected == true -> color.copy(alpha = 0.38f)
            else -> color.copy(alpha = 0.13f)
        },
        MaterialTheme.motionScheme.fastEffectsSpec(),
    )
    val content by animateColorAsState(if (focused) inverse else color, MaterialTheme.motionScheme.fastEffectsSpec())
    val scale by animateFloatAsState(if (focused) 1.08f else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .onFocusChanged {
                    if (focused != it.isFocused) {
                        focused = it.isFocused
                        if (!focused) onFocusLabel(label, false)
                    }
                }.size(size)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }.clip(CircleShape)
                .drawBehind {
                    drawRect(container)
                    if (!focused) drawGlassRim(CircleShape, color, if (selected == true) 1f else 0.7f)
                }.combinedClickable(
                    interactionSource = null,
                    indication = null,
                    role = Role.Button,
                    onLongClick = onLongClick,
                    onClick = onClick,
                ).semantics {
                    contentDescription = label
                    if (selected != null) this.selected = selected
                },
    ) {
        if (loading) {
            val loadingText = stringResource(Res.string.loading)
            LoadingIndicator(color = content, modifier = Modifier.size(iconSize).semantics { contentDescription = loadingText })
        } else {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(iconSize))
        }
    }
}

/** Keeps the focused cover in the middle of the row. */
@OptIn(ExperimentalFoundationApi::class)
private val CenterFocused =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float = offset + size / 2f - containerSize / 2f
    }

/** The queue as one row of covers. It opens on the playing song, and OK plays the focused one. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LensTvQueue(
    uiState: PlayerViewModel.PlayerUiState,
    color: Color,
    canControlPlayback: Boolean,
    onPlay: (entryKey: Long) -> Unit,
    onEditQueue: () -> Unit,
) {
    val items = uiState.queueItems
    val openedIndex = remember { uiState.currentQueueIndex.coerceIn(0, maxOf(items.lastIndex, 0)) }
    var focusedIndex by remember { mutableIntStateOf(openedIndex) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = openedIndex)
    val currentFocusRequester = remember { FocusRequester() }
    val editFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        (if (items.isEmpty()) editFocusRequester else currentFocusRequester).requestFocusWhenReady()
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(vertical = SafeVerticalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = uiState.queueTitle?.takeIf(String::isNotBlank) ?: stringResource(Res.string.queue),
            style = MaterialTheme.typography.titleMedium,
            color = color.copy(alpha = color.alpha * 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = SafeHorizontalPadding),
        )
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val coverSize = minOf(maxHeight * 0.78f, maxWidth * 0.26f)
            CompositionLocalProvider(LocalBringIntoViewSpec provides CenterFocused) {
                LazyRow(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = (maxWidth - coverSize) / 2),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxSize().focusGroup(),
                ) {
                    itemsIndexed(items, key = {
                        index,
                        item,
                        ->
                        uiState.queueEntryKeys.getOrNull(index) ?: "${item.id}#$index"
                    }) { index, item ->
                        LensTvQueueCover(
                            item = item,
                            size = coverSize,
                            color = color,
                            onFocus = { focusedIndex = index },
                            onClick = { if (canControlPlayback) uiState.queueEntryKeys.getOrNull(index)?.let(onPlay) },
                            modifier = if (index == openedIndex) Modifier.focusRequester(currentFocusRequester) else Modifier,
                        )
                    }
                }
            }
        }
        val focusedItem = items.getOrNull(focusedIndex)
        Text(
            text = focusedItem?.title.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = SafeHorizontalPadding),
        )
        Text(
            text = focusedItem?.artists.orEmpty(),
            style = MaterialTheme.typography.titleMedium,
            color = color.copy(alpha = color.alpha * 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = SafeHorizontalPadding, end = SafeHorizontalPadding, bottom = 12.dp),
        )
        LensTvButton(
            icon = MetrolistIcons.AutoMirrored.Filled.QueueMusic,
            label = stringResource(Res.string.edit),
            color = color,
            onFocusLabel = { _, _ -> },
            onClick = onEditQueue,
            modifier = Modifier.focusRequester(editFocusRequester),
        )
    }
}

@Composable
private fun LensTvQueueCover(
    item: PlayerViewModel.QueueItemUiModel,
    size: Dp,
    color: Color,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.1f else 0.9f, MaterialTheme.motionScheme.fastSpatialSpec())
    val coverAlpha by animateFloatAsState(if (focused) 1f else 0.6f, MaterialTheme.motionScheme.fastEffectsSpec())
    val shape = RoundedCornerShape(PlayerArtworkCornerRadius)
    Box(
        modifier
            .onFocusChanged {
                if (it.isFocused && !focused) onFocus()
                focused = it.isFocused
            }.size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = coverAlpha
            }.lensTvFocus(shape, color, LensTvFocus.PLATE, focused)
            .clip(shape)
            .combinedClickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ).semantics { contentDescription = "${item.title}, ${item.artists}" },
    ) {
        AsyncImage(url = item.thumbnail, modifier = Modifier.fillMaxSize())
    }
}
