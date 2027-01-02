@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.metrolist.shared.deviceconnect.JamWindow
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.device_connect_permission_needed
import com.metrolist.shared.generated.resources.jam_copy_link
import com.metrolist.shared.generated.resources.jam_error_camera
import com.metrolist.shared.generated.resources.jam_scan
import com.metrolist.shared.generated.resources.phone_mic_be_microphone
import com.metrolist.shared.generated.resources.phone_mic_be_speaker
import com.metrolist.shared.generated.resources.phone_mic_code_description
import com.metrolist.shared.generated.resources.phone_mic_connected
import com.metrolist.shared.generated.resources.phone_mic_connecting
import com.metrolist.shared.generated.resources.phone_mic_delay
import com.metrolist.shared.generated.resources.phone_mic_delay_high
import com.metrolist.shared.generated.resources.phone_mic_delay_measure
import com.metrolist.shared.generated.resources.phone_mic_delay_measuring
import com.metrolist.shared.generated.resources.phone_mic_delay_unheard
import com.metrolist.shared.generated.resources.phone_mic_description
import com.metrolist.shared.generated.resources.phone_mic_error_busy
import com.metrolist.shared.generated.resources.phone_mic_error_ended
import com.metrolist.shared.generated.resources.phone_mic_error_invalid_link
import com.metrolist.shared.generated.resources.phone_mic_error_no_microphone
import com.metrolist.shared.generated.resources.phone_mic_error_no_network
import com.metrolist.shared.generated.resources.phone_mic_error_no_speaker
import com.metrolist.shared.generated.resources.phone_mic_error_permission
import com.metrolist.shared.generated.resources.phone_mic_error_unreachable
import com.metrolist.shared.generated.resources.phone_mic_howl_hint
import com.metrolist.shared.generated.resources.phone_mic_link_label
import com.metrolist.shared.generated.resources.phone_mic_mute
import com.metrolist.shared.generated.resources.phone_mic_share_hint
import com.metrolist.shared.generated.resources.phone_mic_singing_from
import com.metrolist.shared.generated.resources.phone_mic_stop
import com.metrolist.shared.generated.resources.phone_mic_title
import com.metrolist.shared.generated.resources.phone_mic_unmute
import com.metrolist.shared.karaoke.mic.PhoneMic
import com.metrolist.shared.karaoke.mic.PhoneMicError
import com.metrolist.shared.karaoke.mic.PhoneMicRole
import com.metrolist.shared.karaoke.mic.PhoneMicState
import com.metrolist.shared.karaoke.mic.PhoneMicWindow
import com.metrolist.shared.karaoke.mic.canBePhoneMic
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.setText
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Mount once at the root of each app. [PhoneMicWindow] opens it from anywhere. */
@Composable
fun PhoneMicDialogHost(
    scan: JamScanner? = null,
    withLocalNetwork: PermissionAccess = { action, _ -> action() },
    withMicrophone: PermissionAccess = { action, _ -> action() },
) {
    PopupVisibility(visible = PhoneMicWindow.visible) {
        PhoneMicDialog(scan, withLocalNetwork, withMicrophone)
    }
}

@Composable
private fun PhoneMicDialog(
    scan: JamScanner?,
    withLocalNetwork: PermissionAccess,
    withMicrophone: PermissionAccess,
) {
    val state by PhoneMic.state.collectAsState()
    var problem by remember { mutableStateOf<StringResource?>(null) }
    val invite = PhoneMicWindow.invite
    // A TV or a computer can only be the speaker, so it shows its code right away.
    val canSing = canBePhoneMic && !LocalIsTv.current

    fun beSpeaker() {
        problem = null
        withLocalNetwork(PhoneMic::startSpeaker) { problem = Res.string.device_connect_permission_needed }
    }

    fun sing(link: String) {
        if (JamWindow.offer(link)) {
            PhoneMicWindow.close()
            return
        }
        problem = null
        PhoneMicWindow.clearInvite()
        withLocalNetwork(
            {
                withMicrophone({ PhoneMic.startMicrophone(link) }) { problem = Res.string.phone_mic_error_permission }
            },
            { problem = Res.string.device_connect_permission_needed },
        )
    }

    LaunchedEffect(Unit) {
        if (!canSing && state.role == PhoneMicRole.NONE) beSpeaker()
    }
    val role = if (invite == null) state.role else PhoneMicRole.NONE
    val close = {
        // A live microphone always shows its window, so closing the window ends it.
        if (state.role != PhoneMicRole.SPEAKER) PhoneMic.stop()
        PhoneMicWindow.close()
    }
    AlertDialog(
        // A tap beside the window must not cut the singer off.
        onDismissRequest = { if (role != PhoneMicRole.MICROPHONE) close() },
        icon = {
            Box(Modifier.size(56.dp).background(MicBlue, CircleShape), contentAlignment = Alignment.Center) {
                Icon(MetrolistIcons.Rounded.Mic, null, Modifier.size(30.dp), tint = Color.White)
            }
        },
        title = { Text(stringResource(Res.string.phone_mic_title)) },
        text = {
            Column(
                Modifier.verticalScrollWithDrag(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AnimatedContent(role) { shown ->
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (shown) {
                            PhoneMicRole.NONE -> {
                                PhoneMicMenu(
                                    canSing = canSing,
                                    invite = invite,
                                    onSpeaker = ::beSpeaker,
                                    onScan =
                                        scan?.let { open ->
                                            {
                                                problem = null
                                                open(::sing) { problem = Res.string.jam_error_camera }
                                            }
                                        },
                                    onSing = ::sing,
                                )
                            }

                            PhoneMicRole.SPEAKER -> {
                                PhoneMicSpeakerPage(state)
                            }

                            PhoneMicRole.MICROPHONE -> {
                                PhoneMicSingerPage(state)
                            }
                        }
                    }
                }
                (problem ?: state.error?.message())?.let {
                    Text(
                        stringResource(it),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            if (role != PhoneMicRole.NONE) {
                PhoneMicAction(Res.string.phone_mic_stop) {
                    PhoneMic.stop()
                    if (!canSing) PhoneMicWindow.close()
                }
            }
        },
        dismissButton = { if (role != PhoneMicRole.MICROPHONE) PhoneMicAction(Res.string.close, close) },
    )
}

@Composable
private fun PhoneMicAction(
    label: StringResource,
    onClick: () -> Unit,
) {
    TextButton(onClick = onClick, shapes = ButtonDefaults.shapes()) { Text(stringResource(label)) }
}

@Composable
private fun PhoneMicMenu(
    canSing: Boolean,
    invite: String?,
    onSpeaker: () -> Unit,
    onScan: (() -> Unit)?,
    onSing: (String) -> Unit,
) {
    Text(stringResource(Res.string.phone_mic_description), Modifier.fillMaxWidth())
    if (canSing && invite != null) {
        Button(onClick = { onSing(invite) }, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.phone_mic_be_microphone))
        }
        return
    }
    Button(onClick = onSpeaker, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.phone_mic_be_speaker))
    }
    if (!canSing) return
    if (onScan != null) {
        Text(stringResource(Res.string.phone_mic_be_microphone), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall)
        FilledTonalButton(onClick = onScan, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
            Text(stringResource(Res.string.jam_scan))
        }
    }
    val link = rememberTextFieldState()
    OutlinedTextField(
        state = link,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(Res.string.phone_mic_link_label)) },
        lineLimits = TextFieldLineLimits.SingleLine,
    )
    if (link.text.isNotBlank()) {
        FilledTonalButton(
            onClick = { onSing(link.text.toString()) },
            modifier = Modifier.fillMaxWidth(),
            shapes = ButtonDefaults.shapes(),
        ) { Text(stringResource(Res.string.phone_mic_be_microphone)) }
    }
}

@Composable
private fun PhoneMicSpeakerPage(state: PhoneMicState) {
    val singer = state.connectedTo
    if (singer != null) {
        Text(
            stringResource(Res.string.phone_mic_singing_from, singer),
            Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(stringResource(Res.string.phone_mic_howl_hint), Modifier.fillMaxWidth())
        return
    }
    if (state.link.isEmpty()) return
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var copied by remember(state.link) { mutableStateOf(false) }
    Text(stringResource(Res.string.phone_mic_share_hint), Modifier.fillMaxWidth())
    // Scanners need dark squares on a light border, whatever the theme is.
    Image(
        painter = rememberQrCodePainter(state.link),
        contentDescription = stringResource(Res.string.phone_mic_code_description),
        modifier = Modifier.background(Color.White, RoundedCornerShape(16.dp)).padding(20.dp).size(200.dp),
    )
    if (LocalIsTv.current) return
    TextButton(
        onClick = { val _ = scope.launch { copied = clipboard.setText(state.link) } },
        shapes = ButtonDefaults.shapes(),
    ) { Text(stringResource(if (copied) Res.string.copied else Res.string.jam_copy_link)) }
}

@Composable
private fun PhoneMicSingerPage(state: PhoneMicState) {
    val speaker = state.connectedTo
    if (speaker == null) {
        Text(stringResource(Res.string.phone_mic_connecting), Modifier.fillMaxWidth())
        LinearWavyProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    Text(stringResource(Res.string.phone_mic_connected, speaker), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleMedium)
    Text(stringResource(Res.string.phone_mic_howl_hint), Modifier.fillMaxWidth())
    Button(
        onClick = { PhoneMic.setMuted(!state.muted) },
        modifier = Modifier.fillMaxWidth(),
        shapes = ButtonDefaults.shapes(),
    ) { Text(stringResource(if (state.muted) Res.string.phone_mic_unmute else Res.string.phone_mic_mute)) }
    PhoneMicDelay(state)
    PhoneMicControls()
}

@Composable
private fun PhoneMicDelay(state: PhoneMicState) {
    val delay = state.delayMs
    Text(
        when {
            state.measuring -> stringResource(Res.string.phone_mic_delay_measuring)
            delay == null -> stringResource(Res.string.phone_mic_delay_unheard)
            else -> stringResource(Res.string.phone_mic_delay, delay)
        },
        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    )
    if (state.measuring) return
    if (delay != null && delay > NOTICEABLE_DELAY_MS) Text(stringResource(Res.string.phone_mic_delay_high), Modifier.fillMaxWidth())
    TextButton(onClick = PhoneMic::measureDelay, shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.phone_mic_delay_measure))
    }
}

private const val NOTICEABLE_DELAY_MS = 80

/** Sets the microphone apart from a jam, which uses the accent color. */
private val MicBlue = Color(0xFF0A84FF)

private fun PhoneMicError.message(): StringResource =
    when (this) {
        PhoneMicError.INVALID_LINK -> Res.string.phone_mic_error_invalid_link
        PhoneMicError.NO_NETWORK -> Res.string.phone_mic_error_no_network
        PhoneMicError.NO_MICROPHONE -> Res.string.phone_mic_error_no_microphone
        PhoneMicError.NO_SPEAKER -> Res.string.phone_mic_error_no_speaker
        PhoneMicError.UNREACHABLE -> Res.string.phone_mic_error_unreachable
        PhoneMicError.BUSY -> Res.string.phone_mic_error_busy
        PhoneMicError.ENDED -> Res.string.phone_mic_error_ended
    }
