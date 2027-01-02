@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.metrolist.shared.deviceconnect.AppleMusicJamWindow
import com.metrolist.shared.deviceconnect.DcPlaybackAction
import com.metrolist.shared.deviceconnect.DcPlaybackCommand
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackStatus
import com.metrolist.shared.deviceconnect.JamError
import com.metrolist.shared.deviceconnect.JamRole
import com.metrolist.shared.deviceconnect.JamState
import com.metrolist.shared.deviceconnect.JamWindow
import com.metrolist.shared.deviceconnect.NearbyJam
import com.metrolist.shared.deviceconnect.OtherJamApp
import com.metrolist.shared.deviceconnect.SpotifyJamStep
import com.metrolist.shared.deviceconnect.SpotifyJams
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.apple_music_jam_subtitle
import com.metrolist.shared.generated.resources.apple_music_jam_title
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.device_connect_permission_needed
import com.metrolist.shared.generated.resources.import_provider_apple_music
import com.metrolist.shared.generated.resources.import_provider_spotify
import com.metrolist.shared.generated.resources.jam_accept
import com.metrolist.shared.generated.resources.jam_ask
import com.metrolist.shared.generated.resources.jam_ask_description
import com.metrolist.shared.generated.resources.jam_code_description
import com.metrolist.shared.generated.resources.jam_connecting
import com.metrolist.shared.generated.resources.jam_copy_link
import com.metrolist.shared.generated.resources.jam_decline
import com.metrolist.shared.generated.resources.jam_end
import com.metrolist.shared.generated.resources.jam_error_camera
import com.metrolist.shared.generated.resources.jam_error_ended
import com.metrolist.shared.generated.resources.jam_error_no_network
import com.metrolist.shared.generated.resources.jam_error_not_reached
import com.metrolist.shared.generated.resources.jam_error_refused
import com.metrolist.shared.generated.resources.jam_error_removed
import com.metrolist.shared.generated.resources.jam_error_room_active
import com.metrolist.shared.generated.resources.jam_error_start_failed
import com.metrolist.shared.generated.resources.jam_error_unknown_code
import com.metrolist.shared.generated.resources.jam_error_update_needed
import com.metrolist.shared.generated.resources.jam_fix_hotspot
import com.metrolist.shared.generated.resources.jam_fix_permissions
import com.metrolist.shared.generated.resources.jam_fix_same_wifi
import com.metrolist.shared.generated.resources.jam_guest_help
import com.metrolist.shared.generated.resources.jam_guest_title
import com.metrolist.shared.generated.resources.jam_guests_control
import com.metrolist.shared.generated.resources.jam_guests_control_description
import com.metrolist.shared.generated.resources.jam_join
import com.metrolist.shared.generated.resources.jam_join_question
import com.metrolist.shared.generated.resources.jam_join_title
import com.metrolist.shared.generated.resources.jam_leave
import com.metrolist.shared.generated.resources.jam_link_friend
import com.metrolist.shared.generated.resources.jam_link_friend_description
import com.metrolist.shared.generated.resources.jam_link_or_paste
import com.metrolist.shared.generated.resources.jam_link_paste_here
import com.metrolist.shared.generated.resources.jam_nearby_none
import com.metrolist.shared.generated.resources.jam_nearby_row
import com.metrolist.shared.generated.resources.jam_nearby_title
import com.metrolist.shared.generated.resources.jam_no_guests
import com.metrolist.shared.generated.resources.jam_no_scanner
import com.metrolist.shared.generated.resources.jam_open_other_app
import com.metrolist.shared.generated.resources.jam_other_app
import com.metrolist.shared.generated.resources.jam_other_app_code
import com.metrolist.shared.generated.resources.jam_other_app_row
import com.metrolist.shared.generated.resources.jam_other_app_then
import com.metrolist.shared.generated.resources.jam_person_here
import com.metrolist.shared.generated.resources.jam_playing_here
import com.metrolist.shared.generated.resources.jam_playing_on
import com.metrolist.shared.generated.resources.jam_remove
import com.metrolist.shared.generated.resources.jam_remove_device
import com.metrolist.shared.generated.resources.jam_request
import com.metrolist.shared.generated.resources.jam_request_code
import com.metrolist.shared.generated.resources.jam_scan_ask
import com.metrolist.shared.generated.resources.jam_scan_friend
import com.metrolist.shared.generated.resources.jam_scan_friend_description
import com.metrolist.shared.generated.resources.jam_scan_open
import com.metrolist.shared.generated.resources.jam_scan_qr
import com.metrolist.shared.generated.resources.jam_scan_title
import com.metrolist.shared.generated.resources.jam_settings
import com.metrolist.shared.generated.resources.jam_start
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.generated.resources.jam_together
import com.metrolist.shared.generated.resources.jam_together_description
import com.metrolist.shared.generated.resources.jam_waiting_for_host
import com.metrolist.shared.generated.resources.jam_your_jam
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.spotify_jam_elsewhere
import com.metrolist.shared.generated.resources.spotify_jam_found
import com.metrolist.shared.generated.resources.spotify_jam_join_here
import com.metrolist.shared.generated.resources.spotify_jam_setting
import com.metrolist.shared.generated.resources.spotify_jam_setting_description
import com.metrolist.shared.generated.resources.spotify_jam_subtitle
import com.metrolist.shared.generated.resources.spotify_jam_title
import com.metrolist.shared.generated.resources.spotify_jam_turn_on
import com.metrolist.shared.generated.resources.spotify_jam_warning
import com.metrolist.shared.generated.resources.start
import com.metrolist.shared.karaoke.mic.PhoneMicWindow
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayNames
import com.metrolist.shared.ui.components.controls.Button
import com.metrolist.shared.ui.components.controls.LinearWavyProgressIndicator
import com.metrolist.shared.ui.components.controls.OutlinedTextField
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.design.lens.LensCard
import com.metrolist.shared.ui.design.lens.LensFloatingLayout
import com.metrolist.shared.ui.design.lens.LensIconTile
import com.metrolist.shared.ui.design.lens.LensPill
import com.metrolist.shared.ui.design.lens.LensSwap
import com.metrolist.shared.ui.design.lens.LensTextField
import com.metrolist.shared.ui.design.lens.LensTitle
import com.metrolist.shared.ui.design.lens.LensTopButton
import com.metrolist.shared.ui.design.lens.LensTopButtonsHeight
import com.metrolist.shared.ui.design.lens.LensWaitingBar
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.theme.LensMotion
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.utils.isDesktop
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

/** What the jam screens need from the app around them. */
internal data class JamAccess(
    val manager: DeviceConnectManager,
    val platformContext: Any?,
    val scan: JamScanner?,
    val withLocalNetwork: PermissionAccess,
) {
    companion object {
        var current by mutableStateOf<JamAccess?>(null)
        var pageVisible = false
    }
}

private enum class JamStep { MENU, OTHER_APP, INVITE, HOST, GUEST, SPOTIFY }

private val TwoColumnWidth = 720.dp
private const val HOST_ANSWER_GRACE_MS = 800
private const val STEP_SCALE = 0.94f
private const val OFF_ALPHA = 0.4f

private val SpotifyColor = Color(0xFF1A9C48)
private val AppleMusicColor = Color(0xFFE8304F)

private val PersonColors = listOf(0xFF8A5BD6, 0xFF2F8F83, 0xFFC9683A, 0xFF3F73C8, 0xFFB84A7D, 0xFF6F7F2C).map(::Color)

/** The whole page behind the Jam button or tab. */
@Composable
internal fun JamPage(
    onNavigateBack: (() -> Unit)?,
    bottomInset: Dp,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val access = JamAccess.current
    DisposableEffect(access) {
        JamAccess.pageVisible = access != null
        onDispose {
            JamAccess.pageVisible = false
            access?.manager?.dismissJamError()
        }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.surface) { inset ->
        if (access == null) return@Scaffold
        JamContent(
            access = access,
            invite = null,
            onBack = onNavigateBack,
            backIcon = MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft,
            backLabel = stringResource(Res.string.back),
            actions = actions,
            modifier = Modifier.fillMaxSize(),
            padding =
                PaddingValues(
                    start = 20.dp,
                    top = inset.calculateTopPadding(),
                    end = 20.dp,
                    bottom = maxOf(inset.calculateBottomPadding(), bottomInset) + 16.dp,
                ),
        )
    }
}

/** The jam inside the page or the window. What ends the jam floats at the bottom, away from everything else. */
@Composable
internal fun JamContent(
    access: JamAccess,
    invite: String?,
    onBack: (() -> Unit)?,
    backIcon: ImageVector,
    backLabel: String,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(20.dp),
    background: Color = MaterialTheme.colorScheme.surface,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    val manager = access.manager
    val scope = rememberCoroutineScope()
    val jam by manager.jam.collectAsState()
    val deviceState by manager.state.collectAsState()
    var problem by remember { mutableStateOf<StringResource?>(null) }
    var otherApp by remember { mutableStateOf<Pair<OtherJamApp, String>?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    // The app whose page with the way to join is open.
    var guide by remember { mutableStateOf<OtherJamApp?>(null) }
    val spotify = SpotifyJams.controller

    fun openGuide(app: OtherJamApp?) {
        problem = null
        otherApp = null
        manager.dismissJamError()
        guide = app
    }

    fun run(action: suspend () -> Unit) {
        problem = null
        access.withLocalNetwork(
            { val _ = scope.launch { action() } },
            { problem = Res.string.device_connect_permission_needed },
        )
    }

    fun join(link: String) {
        val fromGuide = guide
        openGuide(null)
        if (AppleMusicJamWindow.offer(link) || PhoneMicWindow.offer(link)) {
            JamWindow.close()
            return
        }
        OtherJamApp.of(link)?.let { other ->
            when {
                other.first != OtherJamApp.SPOTIFY || spotify == null -> {
                    otherApp = other
                }

                // The page with the warning keeps the link, and joins once Spotify Jams are turned on.
                !Settings.shared.spotifyJamEnabled -> {
                    JamWindow.clearInvite()
                    openGuide(OtherJamApp.SPOTIFY)
                    otherApp = other
                }

                fromGuide == OtherJamApp.SPOTIFY -> {
                    spotify.join(other.second)
                }

                else -> {
                    otherApp = other
                }
            }
            return
        }
        run {
            JamWindow.clearInvite()
            manager.joinJam(link, access.platformContext)
        }
    }

    val spotifyState = spotify?.state?.collectAsState()?.value
    val step =
        when {
            invite != null -> JamStep.INVITE
            spotifyState != null && spotifyState.step != SpotifyJamStep.IDLE -> JamStep.SPOTIFY
            jam.role == JamRole.HOST -> JamStep.HOST
            jam.role == JamRole.GUEST -> JamStep.GUEST
            guide != null -> JamStep.OTHER_APP
            else -> JamStep.MENU
        }
    val inGuide = step == JamStep.OTHER_APP
    if (!isDesktop) NavigationBackHandler(enabled = inGuide) { openGuide(null) }
    val host =
        deviceState.peers
            .firstOrNull { it.id == jam.hostId }
            ?.name
            .takeIf { jam.connected }
    val effects = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    LensFloatingLayout(
        modifier = modifier,
        padding = padding,
        maxWidth = 1100.dp,
        background = background,
        top = {
            if (inGuide) {
                LensTopButton(
                    MetrolistIcons.AutoMirrored.Filled.KeyboardArrowLeft,
                    stringResource(Res.string.back),
                    onClick = { openGuide(null) },
                )
            } else if (onBack != null) {
                LensTopButton(backIcon, backLabel, onBack)
            }
            Spacer(Modifier.weight(1f))
            if (step != JamStep.INVITE || actions != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (step != JamStep.INVITE) {
                        LensTopButton(
                            MetrolistIcons.Outlined.Settings,
                            stringResource(Res.string.jam_settings),
                            onClick = { showSettings = !showSettings },
                        )
                    }
                    actions?.invoke(this)
                }
            }
        },
        bottom =
            if (step == JamStep.HOST || step == JamStep.GUEST) {
                {
                    LensPill(
                        onClick = { val _ = scope.launch { manager.stopJam() } },
                        large = true,
                        glass = true,
                        contentColor = MaterialTheme.colorScheme.error,
                    ) { Text(stringResource(if (step == JamStep.HOST) Res.string.jam_end else Res.string.jam_leave)) }
                }
            } else if (step == JamStep.SPOTIFY && spotify != null) {
                {
                    val joined = spotifyState?.step == SpotifyJamStep.JOINED
                    LensPill(
                        onClick = spotify::leave,
                        large = true,
                        glass = true,
                        contentColor = if (joined) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    ) { Text(stringResource(if (joined) Res.string.jam_leave else Res.string.cancel)) }
                }
            } else {
                null
            },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            JamTitle(
                title =
                    when (step) {
                        JamStep.MENU -> Res.string.jam_title
                        JamStep.INVITE -> Res.string.jam_join_title
                        JamStep.HOST -> Res.string.jam_your_jam
                        JamStep.GUEST -> if (host == null) Res.string.jam_title else Res.string.jam_guest_title
                        JamStep.SPOTIFY -> Res.string.spotify_jam_title
                        JamStep.OTHER_APP -> guide?.jamTitle() ?: Res.string.jam_title
                    },
                subtitle =
                    when {
                        step == JamStep.HOST -> stringResource(Res.string.jam_playing_here)
                        step == JamStep.GUEST && host != null -> stringResource(Res.string.jam_playing_on, host)
                        step == JamStep.SPOTIFY -> stringResource(Res.string.spotify_jam_subtitle)
                        guide == OtherJamApp.SPOTIFY && inGuide -> stringResource(Res.string.spotify_jam_subtitle)
                        guide == OtherJamApp.APPLE_MUSIC && inGuide -> stringResource(Res.string.apple_music_jam_subtitle)
                        else -> null
                    },
                besideButtons = onBack == null && !inGuide,
            )
            AnimatedVisibility(showSettings && step != JamStep.INVITE) { JamSettings() }
            val spotifyError = spotifyState?.error.takeIf { step == JamStep.MENU && problem == null && jam.error == null }
            if (spotify != null && spotifyError != null) {
                SpotifyJamProblem(spotify, spotifyError)
            } else {
                JamMessages(
                    problem = problem,
                    error = jam.error,
                    other = otherApp.takeIf { step == JamStep.MENU },
                )
            }
            AnimatedContent(step, transitionSpec = { jamStepMotion(effects) }) { shown ->
                when (shown) {
                    JamStep.MENU -> {
                        JamColumns(
                            first = { StartCard { run { manager.startJam(access.platformContext) } } },
                            second = {
                                Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                    Column {
                                        JamSection(stringResource(Res.string.jam_join_title))
                                        JoinCard(
                                            scan = access.scan,
                                            description =
                                                stringResource(
                                                    if (access.scan == null) {
                                                        Res.string.jam_link_friend_description
                                                    } else {
                                                        Res.string.jam_scan_friend_description
                                                    },
                                                ),
                                            onJoin = ::join,
                                            onNoCamera = { problem = Res.string.jam_error_camera },
                                        ) { OtherAppRows(::openGuide) }
                                    }
                                    Column { NearbyCard(access) { run { manager.joinNearbyJam(it, access.platformContext) } } }
                                }
                            },
                        )
                    }

                    JamStep.OTHER_APP -> {
                        guide?.let { app ->
                            OtherAppGuide(
                                app = app,
                                scan = access.scan,
                                onTurnOn = {
                                    Settings.shared.spotifyJamEnabled = true
                                    otherApp?.let { (_, link) -> join(link) }
                                },
                                onJoin = ::join,
                                onNoCamera = { problem = Res.string.jam_error_camera },
                            )
                        }
                    }

                    JamStep.INVITE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            JamNote(stringResource(Res.string.jam_join_question), MaterialTheme.typography.bodyLarge)
                            LensPill(onClick = { invite?.let(::join) }, prominent = true, large = true) {
                                Text(stringResource(Res.string.jam_join))
                            }
                        }
                    }

                    JamStep.HOST -> {
                        JamColumns(
                            first = { InviteCode(jam.link) },
                            second = { PeopleCard(manager, jam) },
                        )
                    }

                    JamStep.SPOTIFY -> {
                        if (spotify != null && spotifyState != null) SpotifyJamPage(spotify, spotifyState)
                    }

                    JamStep.GUEST -> {
                        if (host != null) GuestPlayer(manager) else GuestWaiting(jam.code)
                    }
                }
            }
        }
    }
}

/** The next step comes forward in place, as on Apple's own screens, instead of sliding in. */
private fun AnimatedContentTransitionScope<JamStep>.jamStepMotion(effects: FiniteAnimationSpec<Float>): ContentTransform =
    (fadeIn(effects) + scaleIn(LensMotion.morph(), STEP_SCALE))
        .togetherWith(fadeOut(effects) + scaleOut(LensMotion.morph(), STEP_SCALE))
        .using(SizeTransform(clip = false) { _, _ -> LensMotion.morph(IntSize.VisibilityThreshold) })

/** A tab has no way back, so its title sits beside the buttons as on the other tabs. */
@Composable
private fun JamTitle(
    title: StringResource,
    subtitle: String?,
    besideButtons: Boolean,
) {
    Column {
        Box(
            Modifier.heightIn(min = LensTopButtonsHeight).padding(end = if (besideButtons) 108.dp else 0.dp),
            contentAlignment = Alignment.CenterStart,
        ) { if (besideButtons) LensTitle(stringResource(title)) }
        if (!besideButtons) LensTitle(stringResource(title))
        if (subtitle != null) JamNote(subtitle, MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun JamMessages(
    problem: StringResource?,
    error: JamError?,
    other: Pair<OtherJamApp, String>?,
) {
    val message = problem ?: error?.message()
    if (message != null) {
        JamProblem(stringResource(message)) {
            if (problem == null && error == JamError.UNREACHABLE) {
                JamNote(stringResource(Res.string.jam_fix_same_wifi))
                JamNote(stringResource(Res.string.jam_fix_hotspot))
                JamNote(stringResource(Res.string.jam_fix_permissions))
            }
        }
    } else if (other != null) {
        val name =
            stringResource(
                when (other.first) {
                    OtherJamApp.APPLE_MUSIC -> Res.string.import_provider_apple_music
                    OtherJamApp.SPOTIFY -> Res.string.import_provider_spotify
                },
            )
        val uriHandler = LocalUriHandler.current
        val spotify = SpotifyJams.controller.takeIf { other.first == OtherJamApp.SPOTIFY && Settings.shared.spotifyJamEnabled }
        JamProblem(stringResource(if (spotify != null) Res.string.spotify_jam_found else Res.string.jam_other_app, name)) {
            if (spotify != null) {
                LensPill(onClick = { spotify.join(other.second) }, prominent = true) {
                    Text(stringResource(Res.string.spotify_jam_join_here))
                }
            }
            LensPill(onClick = { val _ = runCatching { uriHandler.openUri(other.second) } }, prominent = spotify == null) {
                Text(stringResource(Res.string.jam_open_other_app, name))
            }
        }
    }
}

@Composable
internal fun JamProblem(
    message: String,
    help: @Composable ColumnScope.() -> Unit,
) {
    LensCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                message,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
            help()
        }
    }
}

/** Side by side where there is room, and below each other on phones. */
@Composable
internal fun JamColumns(
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= TwoColumnWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(34.dp)) {
                Column(Modifier.weight(1f), content = first)
                Column(Modifier.weight(1f), content = second)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Column(content = first)
                Column(content = second)
            }
        }
    }
}

@Composable
internal fun JamSection(text: String) {
    Text(
        text,
        Modifier.padding(bottom = 9.dp).semantics { heading() },
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
internal fun JamNote(
    text: String,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    textAlign: TextAlign? = null,
) {
    Text(text, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = textAlign)
}

@Composable
private fun JamRow(
    title: String,
    subtitle: String? = null,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 58.dp).padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) JamNote(subtitle)
        }
        action()
    }
}

@Composable
private fun StartCard(onStart: () -> Unit) {
    JamSection(stringResource(Res.string.jam_start))
    LensCard(contentPadding = PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LensIconTile(MetrolistIcons.Outlined.Speaker, strong = true)
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(stringResource(Res.string.jam_together), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                JamNote(stringResource(Res.string.jam_together_description))
            }
        }
        LensPill(onClick = onStart, modifier = Modifier.padding(top = 14.dp), prominent = true, large = true) {
            Text(stringResource(Res.string.start))
        }
    }
}

private fun OtherJamApp.jamTitle(): StringResource =
    when (this) {
        OtherJamApp.APPLE_MUSIC -> Res.string.apple_music_jam_title
        OtherJamApp.SPOTIFY -> Res.string.spotify_jam_title
    }

/** Scanning comes first. A device that cannot scan says so and asks for the link. */
@Composable
private fun JoinCard(
    scan: JamScanner?,
    description: String,
    onJoin: (String) -> Unit,
    onNoCamera: () -> Unit,
    enabled: Boolean = true,
    more: @Composable ColumnScope.() -> Unit = {},
) {
    val link = rememberTextFieldState()
    val join = { onJoin(link.text.toString()) }
    LensCard(contentPadding = PaddingValues(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            LensIconTile(
                if (scan == null) MetrolistIcons.Outlined.VideocamOff else MetrolistIcons.Outlined.QrCodeScanner,
                strong = scan != null,
                large = true,
            )
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                Text(
                    stringResource(if (scan == null) Res.string.jam_link_friend else Res.string.jam_scan_friend),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                JamNote(description)
            }
        }
        if (scan != null) {
            LensPill(
                onClick = { scan(onJoin, onNoCamera) },
                modifier = Modifier.padding(top = 14.dp),
                prominent = true,
                large = true,
                enabled = enabled,
            ) { Text(stringResource(Res.string.jam_scan_qr)) }
        }
        LensTextField(
            state = link,
            placeholder = stringResource(if (scan == null) Res.string.jam_link_paste_here else Res.string.jam_link_or_paste),
            modifier = Modifier.padding(top = 12.dp),
            icon = MetrolistIcons.Outlined.Link,
            enabled = enabled,
            action = {
                if (scan != null && link.text.isNotBlank()) {
                    LensPill(onClick = join, prominent = true) { Text(stringResource(Res.string.jam_join)) }
                }
            },
        )
        if (scan == null) {
            LensPill(
                onClick = join,
                modifier = Modifier.padding(top = 12.dp),
                prominent = true,
                large = true,
                enabled = enabled && link.text.isNotBlank(),
            ) { Text(stringResource(Res.string.jam_join)) }
        }
        more()
    }
}

/** The card above joins these jams too. The rows say so, and lead to what each app needs. */
@Composable
private fun OtherAppRows(onOpen: (OtherJamApp) -> Unit) {
    HorizontalDivider(Modifier.padding(top = 14.dp, bottom = 4.dp))
    listOf(OtherJamApp.SPOTIFY to SpotifyColor, OtherJamApp.APPLE_MUSIC to AppleMusicColor).forEach { (app, color) ->
        JamRow(
            title = stringResource(app.jamTitle()),
            subtitle = stringResource(Res.string.jam_other_app_row),
            leading = { LensIconTile(MetrolistIcons.Outlined.MusicNote, color = color, contentColor = Color.White) },
            modifier =
                Modifier
                    .materialFocusOutline(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { onOpen(app) },
        ) {
            Icon(MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** How to join a friend's jam from another app. Spotify's warning comes before anything else there. */
@Composable
private fun OtherAppGuide(
    app: OtherJamApp,
    scan: JamScanner?,
    onTurnOn: () -> Unit,
    onJoin: (String) -> Unit,
    onNoCamera: () -> Unit,
) {
    val canJoinSpotify = SpotifyJams.controller != null
    val off = app == OtherJamApp.SPOTIFY && canJoinSpotify && !Settings.shared.spotifyJamEnabled
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (app == OtherJamApp.SPOTIFY && !canJoinSpotify) JamNote(stringResource(Res.string.spotify_jam_elsewhere))
        AnimatedVisibility(off) {
            LensCard(contentPadding = PaddingValues(16.dp)) {
                Text(stringResource(Res.string.spotify_jam_warning), color = MaterialTheme.colorScheme.error)
                LensPill(onClick = onTurnOn, modifier = Modifier.padding(top = 14.dp), prominent = true, large = true) {
                    Text(stringResource(Res.string.spotify_jam_turn_on))
                }
            }
        }
        val alpha by animateFloatAsState(if (off) OFF_ALPHA else 1f)
        Column(Modifier.graphicsLayer { this.alpha = alpha }) {
            JamSection(stringResource(if (off) Res.string.jam_other_app_then else Res.string.jam_join))
            val code = stringResource(Res.string.jam_other_app_code, stringResource(app.jamTitle()))
            JoinCard(
                scan = scan,
                description = if (scan == null) stringResource(Res.string.jam_no_scanner) + " " + code else code,
                onJoin = onJoin,
                onNoCamera = onNoCamera,
                enabled = !off,
            )
        }
    }
}

@Composable
private fun NearbyCard(
    access: JamAccess,
    onJoin: (NearbyJam) -> Unit,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var nearby by remember { mutableStateOf(emptyList<NearbyJam>()) }
    var canSearch by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { access.withLocalNetwork({ canSearch = true }, {}) }
    // Looking around costs battery, so it happens only while this card is on screen.
    LaunchedEffect(canSearch, lifecycle) {
        val context = access.platformContext
        if (canSearch && context != null) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { access.manager.nearbyJams(context).collect { nearby = it } }
        }
    }
    JamSection(stringResource(Res.string.jam_nearby_title))
    LensCard {
        Column(Modifier.animateContentSize(LensMotion.morph(IntSize.VisibilityThreshold))) {
            if (nearby.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 62.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LensIconTile(MetrolistIcons.Outlined.Wifi)
                    JamNote(stringResource(Res.string.jam_nearby_none))
                }
            }
            nearby.forEachIndexed { index, jam ->
                key(jam.hostId) {
                    if (index > 0) HorizontalDivider()
                    JamRow(
                        title = jam.name,
                        subtitle = stringResource(Res.string.jam_nearby_row),
                        leading = { LensIconTile(MetrolistIcons.Outlined.Speaker) },
                    ) {
                        LensPill(onClick = { onJoin(jam) }, prominent = true) { Text(stringResource(Res.string.jam_join)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteCode(link: String) {
    if (link.isEmpty()) return
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var copied by remember(link) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Scanners need dark squares on a light border, whatever the theme is.
        Image(
            painter = rememberQrCodePainter(link),
            contentDescription = stringResource(Res.string.jam_code_description),
            modifier = Modifier.background(Color.White, RoundedCornerShape(24.dp)).padding(20.dp).size(172.dp),
        )
        Text(
            stringResource(Res.string.jam_scan_title),
            Modifier.padding(top = 12.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        JamNote(
            stringResource(if (Settings.shared.jamAskBeforeJoining) Res.string.jam_scan_ask else Res.string.jam_scan_open),
            textAlign = TextAlign.Center,
        )
        LensPill(
            onClick = { val _ = scope.launch { copied = clipboard.setText(link) } },
            modifier = Modifier.padding(top = 10.dp),
        ) { Text(stringResource(if (copied) Res.string.copied else Res.string.jam_copy_link)) }
    }
}

@Composable
private fun PeopleCard(
    manager: DeviceConnectManager,
    jam: JamState,
) {
    val deviceState by manager.state.collectAsState()
    val guests = deviceState.peers.filter { it.id in deviceState.jamPeerIds }
    LensCard {
        Column(Modifier.animateContentSize(LensMotion.morph(IntSize.VisibilityThreshold))) {
            jam.requests.forEachIndexed { index, request ->
                key(request.id) {
                    if (index > 0) HorizontalDivider()
                    JamRow(
                        title = stringResource(Res.string.jam_request, request.name),
                        subtitle = stringResource(Res.string.jam_request_code, request.code),
                        leading = { PersonInitial(request.name) },
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 11.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        LensPill(onClick = { manager.answerJamRequest(request.id, false) }) {
                            Text(stringResource(Res.string.jam_decline))
                        }
                        LensPill(onClick = { manager.answerJamRequest(request.id, true) }, prominent = true) {
                            Text(stringResource(Res.string.jam_accept))
                        }
                    }
                }
            }
            if (guests.isEmpty() && jam.requests.isEmpty()) {
                Box(Modifier.heightIn(min = 54.dp), contentAlignment = Alignment.CenterStart) {
                    JamNote(stringResource(Res.string.jam_no_guests))
                }
            }
            guests.forEachIndexed { index, guest ->
                key(guest.id) {
                    if (index > 0 || jam.requests.isNotEmpty()) HorizontalDivider()
                    JamRow(
                        title = guest.name,
                        subtitle = stringResource(Res.string.jam_person_here),
                        leading = { PersonInitial(guest.name) },
                    ) {
                        val label = stringResource(Res.string.jam_remove_device, guest.name)
                        LensPill(
                            onClick = { manager.removeJamGuest(guest.id) },
                            modifier = Modifier.semantics { contentDescription = label },
                        ) { Text(stringResource(Res.string.jam_remove)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonInitial(name: String) {
    Box(
        Modifier.size(40.dp).background(PersonColors[name.hashCode().mod(PersonColors.size)], CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.trim().take(1).uppercase(), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GuestWaiting(code: String) {
    // A host that does not ask lets people in at once, so the code would only flash by.
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(code) {
        waiting = false
        if (code.isNotEmpty()) {
            delay(HOST_ANSWER_GRACE_MS.milliseconds)
            waiting = true
        }
    }
    LensCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(if (waiting) Res.string.jam_waiting_for_host else Res.string.jam_connecting),
                style = MaterialTheme.typography.titleMedium,
            )
            if (waiting) JamNote(stringResource(Res.string.jam_request_code, code))
            LensWaitingBar()
        }
    }
}

@Composable
private fun GuestPlayer(manager: DeviceConnectManager) {
    val sync by manager.remote.state.collectAsState()
    val snapshot by manager.remote.snapshot.collectAsState()
    val playback = snapshot?.playback
    val song = remember(playback?.queue) { playback?.queue?.let { it.displayedItems.getOrNull(it.currentIndex) } }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (playback != null && song != null) {
            AsyncImage(song.thumbnail, Modifier.widthIn(max = 270.dp).fillMaxWidth().aspectRatio(1f), shape = RoundedCornerShape(22.dp))
            Text(
                song.title,
                Modifier.padding(top = 14.dp),
                fontSize = 23.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            JamNote(song.artists.displayNames())
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                JamPlayerButton(
                    icon = if (playback.playing) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    label = stringResource(if (playback.playing) Res.string.pause else Res.string.play),
                ) {
                    val action = if (playback.playing) DcPlaybackAction.PAUSE else DcPlaybackAction.PLAY
                    val _ = manager.remote.intercept(DcPlaybackCommand(action), requireActiveSession = true)
                }
                JamPlayerButton(MetrolistIcons.Rounded.FastForward, stringResource(Res.string.next)) {
                    val _ = manager.remote.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT), requireActiveSession = true)
                }
            }
        }
        LensCard(contentPadding = PaddingValues(16.dp)) {
            JamNote(stringResource(Res.string.jam_guest_help))
            DeviceConnectPlaybackStatus(sync)
        }
    }
}

@Composable
internal fun JamPlayerButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(56.dp).materialFocusOutline(CircleShape),
        shapes = IconButtonDefaults.shapes(),
    ) { LensSwap(icon) { Icon(it, label, Modifier.size(38.dp)) } }
}

@Composable
private fun JamSettings() {
    val settings = Settings.shared
    LensCard(contentPadding = PaddingValues(0.dp)) {
        JamSwitch(Res.string.jam_ask, Res.string.jam_ask_description, settings.jamAskBeforeJoining) {
            settings.jamAskBeforeJoining = it
        }
        HorizontalDivider(Modifier.padding(horizontal = 14.dp))
        JamSwitch(Res.string.jam_guests_control, Res.string.jam_guests_control_description, settings.jamGuestsControlQueue) {
            settings.jamGuestsControlQueue = it
        }
        SpotifyJams.controller?.let { spotify ->
            HorizontalDivider(Modifier.padding(horizontal = 14.dp))
            JamSwitch(Res.string.spotify_jam_setting, Res.string.spotify_jam_setting_description, settings.spotifyJamEnabled) {
                settings.spotifyJamEnabled = it
                if (!it) spotify.signOut()
            }
        }
    }
}

@Composable
private fun JamSwitch(
    title: StringResource,
    description: StringResource,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            JamNote(stringResource(description))
        }
        ExpressiveSwitch(checked = checked, onCheckedChange = null)
    }
}

private fun JamError.message(): StringResource =
    when (this) {
        JamError.INVALID_LINK -> Res.string.jam_error_unknown_code
        JamError.UPDATE_NEEDED -> Res.string.jam_error_update_needed
        JamError.NO_NETWORK -> Res.string.jam_error_no_network
        JamError.START_FAILED -> Res.string.jam_error_start_failed
        JamError.ROOM_ACTIVE -> Res.string.jam_error_room_active
        JamError.UNREACHABLE -> Res.string.jam_error_not_reached
        JamError.DECLINED -> Res.string.jam_error_refused
        JamError.ENDED -> Res.string.jam_error_ended
        JamError.REMOVED -> Res.string.jam_error_removed
    }
