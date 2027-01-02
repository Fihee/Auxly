@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.deviceconnect.DeviceConnectManager
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackStatus
import com.metrolist.shared.deviceconnect.JamError
import com.metrolist.shared.deviceconnect.JamRole
import com.metrolist.shared.deviceconnect.JamState
import com.metrolist.shared.deviceconnect.JamWindow
import com.metrolist.shared.deviceconnect.NearbyJam
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.device_connect_permission_needed
import com.metrolist.shared.generated.resources.jam_accept
import com.metrolist.shared.generated.resources.jam_code_description
import com.metrolist.shared.generated.resources.jam_connected
import com.metrolist.shared.generated.resources.jam_connecting
import com.metrolist.shared.generated.resources.jam_copy_link
import com.metrolist.shared.generated.resources.jam_decline
import com.metrolist.shared.generated.resources.jam_description
import com.metrolist.shared.generated.resources.jam_end
import com.metrolist.shared.generated.resources.jam_error_camera
import com.metrolist.shared.generated.resources.jam_error_declined
import com.metrolist.shared.generated.resources.jam_error_ended
import com.metrolist.shared.generated.resources.jam_error_invalid_link
import com.metrolist.shared.generated.resources.jam_error_no_network
import com.metrolist.shared.generated.resources.jam_error_room_active
import com.metrolist.shared.generated.resources.jam_error_start_failed
import com.metrolist.shared.generated.resources.jam_error_unreachable
import com.metrolist.shared.generated.resources.jam_guests
import com.metrolist.shared.generated.resources.jam_join
import com.metrolist.shared.generated.resources.jam_join_nearby
import com.metrolist.shared.generated.resources.jam_join_question
import com.metrolist.shared.generated.resources.jam_leave
import com.metrolist.shared.generated.resources.jam_link_label
import com.metrolist.shared.generated.resources.jam_nearby
import com.metrolist.shared.generated.resources.jam_no_guests
import com.metrolist.shared.generated.resources.jam_open
import com.metrolist.shared.generated.resources.jam_request
import com.metrolist.shared.generated.resources.jam_request_code
import com.metrolist.shared.generated.resources.jam_scan
import com.metrolist.shared.generated.resources.jam_share_hint
import com.metrolist.shared.generated.resources.jam_start
import com.metrolist.shared.generated.resources.jam_title
import com.metrolist.shared.generated.resources.jam_waiting
import com.metrolist.shared.karaoke.mic.PhoneMicWindow
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Runs an action once the app has a permission, or reports that the user refused. */
typealias PermissionAccess = (action: () -> Unit, onDenied: () -> Unit) -> Unit

/** Opens the camera and passes on the text of the scanned code. */
typealias JamScanner = (onCode: (String) -> Unit, onUnavailable: () -> Unit) -> Unit

private enum class JamPage { MENU, INVITE, HOST, GUEST }

/** Mount once at the root of each app. [JamWindow] opens it from anywhere. */
@Composable
fun JamDialogHost(
    manager: DeviceConnectManager,
    platformContext: Any?,
    scan: JamScanner? = null,
    withLocalNetwork: PermissionAccess = { action, _ -> action() },
) {
    val jam by manager.jam.collectAsState()
    // Someone who asks to join needs an answer, wherever the host is in the app.
    LaunchedEffect(jam.requests.lastOrNull()?.id) { if (jam.requests.isNotEmpty()) JamWindow.open() }
    PopupVisibility(visible = JamWindow.visible) {
        JamDialog(manager, platformContext, scan, withLocalNetwork)
    }
}

@Composable
fun JamButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(onClick = onClick, modifier = modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.jam_open))
    }
}

@Composable
private fun JamDialog(
    manager: DeviceConnectManager,
    platformContext: Any?,
    scan: JamScanner?,
    withLocalNetwork: PermissionAccess,
) {
    val scope = rememberCoroutineScope()
    val jam by manager.jam.collectAsState()
    val deviceState by manager.state.collectAsState()
    var problem by remember { mutableStateOf<StringResource?>(null) }
    val invite = JamWindow.invite
    var nearby by remember { mutableStateOf(emptyList<NearbyJam>()) }
    var canSearch by remember { mutableStateOf(false) }

    fun run(action: suspend () -> Unit) {
        problem = null
        withLocalNetwork(
            { val _ = scope.launch { action() } },
            { problem = Res.string.device_connect_permission_needed },
        )
    }

    fun join(link: String) {
        if (PhoneMicWindow.offer(link)) {
            JamWindow.close()
            return
        }
        run {
            JamWindow.clearInvite()
            manager.joinJam(link, platformContext)
        }
    }

    val page =
        when {
            invite != null -> JamPage.INVITE
            jam.role == JamRole.HOST -> JamPage.HOST
            jam.role == JamRole.GUEST -> JamPage.GUEST
            else -> JamPage.MENU
        }
    val close = {
        manager.dismissJamError()
        JamWindow.close()
    }
    // Looking around costs battery, so it happens only while this page is open.
    LaunchedEffect(page) {
        if (page == JamPage.MENU && !canSearch) withLocalNetwork({ canSearch = true }, {})
    }
    LaunchedEffect(page, canSearch) {
        if (page == JamPage.MENU && canSearch && platformContext != null) manager.nearbyJams(platformContext).collect { nearby = it }
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(Res.string.jam_title)) },
        text = {
            Column(
                Modifier.verticalScrollWithDrag(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedContent(page) { shown ->
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (shown) {
                            JamPage.MENU -> {
                                JamMenu(
                                    nearby = nearby,
                                    onJoinNearby = { run { manager.joinNearbyJam(it, platformContext) } },
                                    onScan =
                                        scan?.let { open ->
                                            {
                                                problem = null
                                                open(::join) { problem = Res.string.jam_error_camera }
                                            }
                                        },
                                    onStart = { run { manager.startJam(platformContext) } },
                                    onJoin = ::join,
                                )
                            }

                            JamPage.INVITE -> {
                                Text(stringResource(Res.string.jam_join_question), Modifier.fillMaxWidth())
                            }

                            JamPage.HOST -> {
                                JamHostPage(
                                    jam = jam,
                                    onAnswer = manager::answerJamRequest,
                                    guests = deviceState.peers.filter { it.id in deviceState.jamPeerIds }.map { it.name },
                                )
                            }

                            JamPage.GUEST -> {
                                val host = deviceState.peers.firstOrNull { it.id == jam.hostId }?.name
                                val waitingFor = jam.waitingFor
                                if (waitingFor != null) {
                                    Text(stringResource(Res.string.jam_waiting, waitingFor), Modifier.fillMaxWidth())
                                    if (jam.code.isNotEmpty()) {
                                        Text(stringResource(Res.string.jam_request_code, jam.code), Modifier.fillMaxWidth())
                                    }
                                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                                } else if (jam.connected && host != null) {
                                    Text(stringResource(Res.string.jam_connected, host), Modifier.fillMaxWidth())
                                } else {
                                    Text(stringResource(Res.string.jam_connecting), Modifier.fillMaxWidth())
                                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                                }
                                val playback by manager.remote.state.collectAsState()
                                DeviceConnectPlaybackStatus(playback)
                            }
                        }
                    }
                }
                (problem ?: jam.error?.message())?.let {
                    Text(
                        stringResource(it),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            when (page) {
                JamPage.MENU -> {}

                JamPage.INVITE -> {
                    JamAction(Res.string.jam_join) { invite?.let(::join) }
                }

                JamPage.HOST -> {
                    JamAction(Res.string.jam_end) { val _ = scope.launch { manager.stopJam() } }
                }

                JamPage.GUEST -> {
                    JamAction(Res.string.jam_leave) { val _ = scope.launch { manager.stopJam() } }
                }
            }
        },
        dismissButton = { JamAction(Res.string.close, close) },
    )
}

@Composable
private fun JamAction(
    label: StringResource,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(stringResource(label)) }
}

@Composable
private fun JamMenu(
    nearby: List<NearbyJam>,
    onJoinNearby: (NearbyJam) -> Unit,
    onScan: (() -> Unit)?,
    onStart: () -> Unit,
    onJoin: (String) -> Unit,
) {
    val link = rememberTextFieldState()
    Text(stringResource(Res.string.jam_description), Modifier.fillMaxWidth())
    AnimatedVisibility(nearby.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.jam_nearby), style = MaterialTheme.typography.titleSmall)
            nearby.forEach { jam ->
                FilledTonalButton(
                    onClick = { onJoinNearby(jam) },
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) { Text(stringResource(Res.string.jam_join_nearby, jam.name)) }
            }
        }
    }
    Button(onClick = onStart, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.jam_start))
    }
    if (onScan != null) {
        FilledTonalButton(onClick = onScan, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.jam_scan))
        }
    }
    OutlinedTextField(
        state = link,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(Res.string.jam_link_label)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        trailingIcon = {
            if (link.text.isNotBlank()) JamAction(Res.string.jam_join) { onJoin(link.text.toString()) }
        },
    )
}

@Composable
private fun JamHostPage(
    jam: JamState,
    guests: List<String>,
    onAnswer: (requestId: String, accept: Boolean) -> Unit,
) {
    jam.requests.forEach { request ->
        key(request.id) {
            Column(Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.jam_request, request.name), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(Res.string.jam_request_code, request.code))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    JamAction(Res.string.jam_decline) { onAnswer(request.id, false) }
                    JamAction(Res.string.jam_accept) { onAnswer(request.id, true) }
                }
            }
        }
    }
    if (jam.link.isNotEmpty()) {
        val scope = rememberCoroutineScope()
        val clipboard = LocalClipboard.current
        var copied by remember(jam.link) { mutableStateOf(false) }
        Text(stringResource(Res.string.jam_share_hint), Modifier.fillMaxWidth())
        // Scanners need dark squares on a light border, whatever the theme is.
        Image(
            painter = rememberQrCodePainter(jam.link),
            contentDescription = stringResource(Res.string.jam_code_description),
            modifier = Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(20.dp).size(200.dp),
        )
        TextButton(
            onClick = { val _ = scope.launch { copied = clipboard.setText(jam.link) } },
            shapes = ButtonDefaults.shapes(),
        ) { Text(stringResource(if (copied) Res.string.copied else Res.string.jam_copy_link)) }
    }
    Text(
        if (guests.isEmpty()) {
            stringResource(Res.string.jam_no_guests)
        } else {
            stringResource(Res.string.jam_guests, guests.joinToString())
        },
        Modifier.fillMaxWidth(),
    )
}

private fun JamError.message(): StringResource =
    when (this) {
        JamError.INVALID_LINK -> Res.string.jam_error_invalid_link
        JamError.NO_NETWORK -> Res.string.jam_error_no_network
        JamError.START_FAILED -> Res.string.jam_error_start_failed
        JamError.ROOM_ACTIVE -> Res.string.jam_error_room_active
        JamError.UNREACHABLE -> Res.string.jam_error_unreachable
        JamError.DECLINED -> Res.string.jam_error_declined
        JamError.ENDED -> Res.string.jam_error_ended
    }
