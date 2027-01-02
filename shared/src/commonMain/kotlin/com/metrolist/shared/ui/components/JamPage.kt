@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.metrolist.shared.deviceconnect.AppleMusicJamWindow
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
import com.metrolist.shared.generated.resources.jam_guests_control
import com.metrolist.shared.generated.resources.jam_guests_control_description
import com.metrolist.shared.generated.resources.jam_in_a_jam
import com.metrolist.shared.generated.resources.jam_join
import com.metrolist.shared.generated.resources.jam_join_description
import com.metrolist.shared.generated.resources.jam_join_question
import com.metrolist.shared.generated.resources.jam_join_title
import com.metrolist.shared.generated.resources.jam_joined
import com.metrolist.shared.generated.resources.jam_leave
import com.metrolist.shared.generated.resources.jam_link_label
import com.metrolist.shared.generated.resources.jam_nearby
import com.metrolist.shared.generated.resources.jam_no_guests
import com.metrolist.shared.generated.resources.jam_open_other_app
import com.metrolist.shared.generated.resources.jam_other_app
import com.metrolist.shared.generated.resources.jam_people
import com.metrolist.shared.generated.resources.jam_playing_here
import com.metrolist.shared.generated.resources.jam_remove
import com.metrolist.shared.generated.resources.jam_remove_device
import com.metrolist.shared.generated.resources.jam_request
import com.metrolist.shared.generated.resources.jam_request_code
import com.metrolist.shared.generated.resources.jam_scan
import com.metrolist.shared.generated.resources.jam_scan_to_join
import com.metrolist.shared.generated.resources.jam_searching
import com.metrolist.shared.generated.resources.jam_settings
import com.metrolist.shared.generated.resources.jam_start
import com.metrolist.shared.generated.resources.jam_start_description
import com.metrolist.shared.generated.resources.jam_waiting_for_host
import com.metrolist.shared.generated.resources.jam_your_jam
import com.metrolist.shared.generated.resources.spotify_jam_found
import com.metrolist.shared.generated.resources.spotify_jam_join_here
import com.metrolist.shared.generated.resources.spotify_jam_setting
import com.metrolist.shared.generated.resources.spotify_jam_setting_description
import com.metrolist.shared.karaoke.mic.PhoneMicWindow
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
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

private enum class JamStep { MENU, INVITE, HOST, GUEST, SPOTIFY }

private val CardShape = RoundedCornerShape(20.dp)
private val TwoColumnWidth = 720.dp
private const val HOST_ANSWER_GRACE_MS = 800

/** The whole page behind the Jam button or tab. */
@Composable
internal fun JamPage(
    padding: PaddingValues,
    bottomInset: Dp,
) {
    val access = JamAccess.current ?: return
    DisposableEffect(Unit) {
        JamAccess.pageVisible = true
        onDispose {
            JamAccess.pageVisible = false
            access.manager.dismissJamError()
        }
    }
    Box(Modifier.fillMaxSize().padding(padding).verticalScrollWithDrag(rememberScrollState())) {
        JamContent(
            access = access,
            invite = null,
            modifier =
                Modifier
                    .widthIn(max = 1000.dp)
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp + bottomInset),
            cardColor = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
internal fun JamContent(
    access: JamAccess,
    invite: String?,
    modifier: Modifier,
    cardColor: Color,
) {
    val manager = access.manager
    val scope = rememberCoroutineScope()
    val jam by manager.jam.collectAsState()
    var problem by remember { mutableStateOf<StringResource?>(null) }
    var otherApp by remember { mutableStateOf<Pair<OtherJamApp, String>?>(null) }

    fun run(action: suspend () -> Unit) {
        problem = null
        access.withLocalNetwork(
            { val _ = scope.launch { action() } },
            { problem = Res.string.device_connect_permission_needed },
        )
    }

    fun join(link: String) {
        otherApp = null
        if (AppleMusicJamWindow.offer(link) || PhoneMicWindow.offer(link)) {
            JamWindow.close()
            return
        }
        OtherJamApp.of(link)?.let {
            problem = null
            manager.dismissJamError()
            otherApp = it
            return
        }
        run {
            JamWindow.clearInvite()
            manager.joinJam(link, access.platformContext)
        }
    }

    val spotify = SpotifyJams.controller
    val spotifyState = spotify?.state?.collectAsState()?.value
    val step =
        when {
            invite != null -> JamStep.INVITE
            spotifyState != null && spotifyState.step != SpotifyJamStep.IDLE -> JamStep.SPOTIFY
            jam.role == JamRole.HOST -> JamStep.HOST
            jam.role == JamRole.GUEST -> JamStep.GUEST
            else -> JamStep.MENU
        }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        val message = problem ?: jam.error?.message()
        val other = otherApp
        if (message != null) {
            JamProblem(stringResource(message)) {
                if (problem == null && jam.error == JamError.UNREACHABLE) {
                    JamNote(stringResource(Res.string.jam_fix_same_wifi))
                    JamNote(stringResource(Res.string.jam_fix_hotspot))
                    JamNote(stringResource(Res.string.jam_fix_permissions))
                }
            }
        } else if (spotifyState?.error != null && step == JamStep.MENU) {
            SpotifyJamProblem(spotify, spotifyState.error)
        } else if (other != null && step == JamStep.MENU) {
            val name =
                stringResource(
                    when (other.first) {
                        OtherJamApp.APPLE_MUSIC -> Res.string.import_provider_apple_music
                        OtherJamApp.SPOTIFY -> Res.string.import_provider_spotify
                    },
                )
            val uriHandler = LocalUriHandler.current
            val joinsHere = other.first == OtherJamApp.SPOTIFY && spotify != null && Settings.shared.spotifyJamEnabled
            JamProblem(stringResource(if (joinsHere) Res.string.spotify_jam_found else Res.string.jam_other_app, name)) {
                if (joinsHere) {
                    Button(onClick = { spotify.join(other.second) }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.spotify_jam_join_here))
                    }
                }
                FilledTonalButton(
                    onClick = { val _ = runCatching { uriHandler.openUri(other.second) } },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.jam_open_other_app, name)) }
            }
        }
        AnimatedContent(step) { shown ->
            when (shown) {
                JamStep.MENU -> {
                    JamColumns(
                        first = {
                            JamCard(cardColor) {
                                JamHeading(MetrolistIcons.Outlined.Group, stringResource(Res.string.jam_start))
                                JamNote(stringResource(Res.string.jam_start_description))
                                Button(
                                    onClick = { run { manager.startJam(access.platformContext) } },
                                    modifier = Modifier.fillMaxWidth(),
                                    shapes = ButtonDefaults.shapes(),
                                ) { Text(stringResource(Res.string.jam_start)) }
                            }
                        },
                        second = {
                            JoinCard(
                                access = access,
                                color = cardColor,
                                onJoinNearby = { run { manager.joinNearbyJam(it, access.platformContext) } },
                                onJoin = ::join,
                                onNoCamera = { problem = Res.string.jam_error_camera },
                            )
                        },
                        belowFirst = { JamSettings(cardColor) },
                    )
                }

                JamStep.INVITE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(Res.string.jam_join_question))
                        Button(
                            onClick = { invite?.let(::join) },
                            modifier = Modifier.fillMaxWidth(),
                            shapes = ButtonDefaults.shapes(),
                        ) { Text(stringResource(Res.string.jam_join)) }
                    }
                }

                JamStep.HOST -> {
                    JamColumns(
                        first = { InviteCard(jam.link, cardColor) },
                        second = {
                            PeopleCard(manager, jam, cardColor)
                            JamSettings(cardColor)
                            StopButton(Res.string.jam_end) { val _ = scope.launch { manager.stopJam() } }
                        },
                    )
                }

                JamStep.SPOTIFY -> {
                    if (spotify != null && spotifyState != null) SpotifyJamPage(spotify, spotifyState, cardColor)
                }

                JamStep.GUEST -> {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        GuestCard(manager, jam, cardColor)
                        StopButton(Res.string.jam_leave) { val _ = scope.launch { manager.stopJam() } }
                    }
                }
            }
        }
    }
}

@Composable
internal fun JamProblem(
    message: String,
    help: @Composable ColumnScope.() -> Unit,
) {
    JamCard(MaterialTheme.colorScheme.surfaceContainerHigh) {
        Text(
            message,
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        help()
    }
}

/** Side by side where there is room, and below each other on phones, with [belowFirst] last. */
@Composable
private fun JamColumns(
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
    belowFirst: @Composable ColumnScope.() -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= TwoColumnWidth) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
                    first()
                    belowFirst()
                }
                Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp), content = second)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                first()
                second()
                belowFirst()
            }
        }
    }
}

@Composable
internal fun JamCard(
    color: Color,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), shape = CardShape, color = color) {
        Column(Modifier.padding(16.dp).animateContentSize(), Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun JamHeading(
    icon: ImageVector,
    text: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            text,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
internal fun JamNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun StopButton(
    label: StringResource,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) { Text(stringResource(label)) }
}

@Composable
private fun JoinCard(
    access: JamAccess,
    color: Color,
    onJoinNearby: (NearbyJam) -> Unit,
    onJoin: (String) -> Unit,
    onNoCamera: () -> Unit,
) {
    val link = rememberTextFieldState()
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
    JamCard(color) {
        JamHeading(MetrolistIcons.Outlined.Devices, stringResource(Res.string.jam_join_title))
        JamNote(stringResource(Res.string.jam_join_description))
        if (nearby.isEmpty()) {
            JamNote(stringResource(Res.string.jam_searching))
        } else {
            Text(stringResource(Res.string.jam_nearby), style = MaterialTheme.typography.titleSmall)
            nearby.forEach { jam ->
                key(jam.hostId) {
                    PersonRow(jam.name) {
                        Button(onClick = { onJoinNearby(jam) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.jam_join))
                        }
                    }
                }
            }
        }
        access.scan?.let { open ->
            FilledTonalButton(
                onClick = { open(onJoin, onNoCamera) },
                modifier = Modifier.fillMaxWidth(),
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.jam_scan)) }
        }
        OutlinedTextField(
            state = link,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(Res.string.jam_link_label)) },
            lineLimits = TextFieldLineLimits.SingleLine,
            trailingIcon = {
                if (link.text.isNotBlank()) {
                    TextButton(onClick = { onJoin(link.text.toString()) }, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.jam_join))
                    }
                }
            },
        )
    }
}

@Composable
private fun InviteCard(
    link: String,
    color: Color,
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var copied by remember(link) { mutableStateOf(false) }
    JamCard(color) {
        JamHeading(MetrolistIcons.Outlined.Group, stringResource(Res.string.jam_your_jam))
        JamNote(stringResource(Res.string.jam_playing_here))
        if (link.isNotEmpty()) {
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                // Scanners need dark squares on a light border, whatever the theme is.
                Image(
                    painter = rememberQrCodePainter(link),
                    contentDescription = stringResource(Res.string.jam_code_description),
                    modifier = Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(20.dp).size(200.dp),
                )
                JamNote(stringResource(Res.string.jam_scan_to_join))
                FilledTonalButton(
                    onClick = { val _ = scope.launch { copied = clipboard.setText(link) } },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(if (copied) Res.string.copied else Res.string.jam_copy_link)) }
            }
        }
    }
}

@Composable
private fun PeopleCard(
    manager: DeviceConnectManager,
    jam: JamState,
    color: Color,
) {
    val deviceState by manager.state.collectAsState()
    val guests = deviceState.peers.filter { it.id in deviceState.jamPeerIds }
    JamCard(color) {
        Text(
            stringResource(Res.string.jam_people),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        jam.requests.forEach { request ->
            key(request.id) {
                Column(Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.jam_request, request.name), style = MaterialTheme.typography.titleMedium)
                    JamNote(stringResource(Res.string.jam_request_code, request.code))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { manager.answerJamRequest(request.id, false) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.jam_decline))
                        }
                        TextButton(onClick = { manager.answerJamRequest(request.id, true) }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.jam_accept))
                        }
                    }
                }
            }
        }
        if (guests.isEmpty() && jam.requests.isEmpty()) JamNote(stringResource(Res.string.jam_no_guests))
        guests.forEach { guest ->
            key(guest.id) {
                PersonRow(guest.name) {
                    val label = stringResource(Res.string.jam_remove_device, guest.name)
                    TextButton(
                        onClick = { manager.removeJamGuest(guest.id) },
                        modifier = Modifier.semantics { contentDescription = label },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.jam_remove)) }
                }
            }
        }
    }
}

@Composable
private fun PersonRow(
    name: String,
    action: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(MetrolistIcons.Outlined.Devices, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            name,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        action()
    }
}

@Composable
private fun GuestCard(
    manager: DeviceConnectManager,
    jam: JamState,
    color: Color,
) {
    val deviceState by manager.state.collectAsState()
    val playback by manager.remote.state.collectAsState()
    val host = deviceState.peers.firstOrNull { it.id == jam.hostId }?.name
    JamCard(color) {
        if (jam.connected && host != null) {
            JamHeading(MetrolistIcons.Outlined.Group, stringResource(Res.string.jam_in_a_jam))
            JamNote(stringResource(Res.string.jam_joined, host))
            DeviceConnectPlaybackStatus(playback)
        } else {
            // A host that does not ask lets people in at once, so the code would only flash by.
            var waiting by remember { mutableStateOf(false) }
            LaunchedEffect(jam.code) {
                waiting = false
                if (jam.code.isNotEmpty()) {
                    delay(HOST_ANSWER_GRACE_MS.milliseconds)
                    waiting = true
                }
            }
            Text(stringResource(if (waiting) Res.string.jam_waiting_for_host else Res.string.jam_connecting))
            if (waiting) JamNote(stringResource(Res.string.jam_request_code, jam.code))
            LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun JamSettings(color: Color) {
    val settings = Settings.shared
    var open by remember { mutableStateOf(false) }
    Surface(onClick = { open = !open }, modifier = Modifier.fillMaxWidth(), shape = CardShape, color = color) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(MetrolistIcons.Outlined.Settings, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.jam_settings), style = MaterialTheme.typography.titleMedium)
        }
    }
    AnimatedVisibility(open) {
        Surface(Modifier.fillMaxWidth(), shape = CardShape, color = color) {
            Column {
                JamSwitch(Res.string.jam_ask, Res.string.jam_ask_description, settings.jamAskBeforeJoining) {
                    settings.jamAskBeforeJoining = it
                }
                JamSwitch(Res.string.jam_guests_control, Res.string.jam_guests_control_description, settings.jamGuestsControlQueue) {
                    settings.jamGuestsControlQueue = it
                }
                SpotifyJams.controller?.let { spotify ->
                    JamSwitch(Res.string.spotify_jam_setting, Res.string.spotify_jam_setting_description, settings.spotifyJamEnabled) {
                        settings.spotifyJamEnabled = it
                        if (!it) spotify.signOut()
                    }
                }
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
        Modifier.fillMaxWidth().toggleable(checked, role = Role.Switch, onValueChange = onChange).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            JamNote(stringResource(description))
        }
        Switch(checked = checked, onCheckedChange = null)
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
