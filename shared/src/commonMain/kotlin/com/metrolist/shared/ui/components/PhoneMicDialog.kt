@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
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
import com.metrolist.shared.ui.components.controls.LinearWavyProgressIndicator
import com.metrolist.shared.ui.components.controls.OutlinedTextField
import com.metrolist.shared.ui.components.controls.lensAccentFill
import com.metrolist.shared.ui.components.controls.lensOnAccentFill
import com.metrolist.shared.ui.design.lens.LensCard
import com.metrolist.shared.ui.design.lens.LensFloatingLayout
import com.metrolist.shared.ui.design.lens.LensPanelDialog
import com.metrolist.shared.ui.design.lens.LensPill
import com.metrolist.shared.ui.design.lens.LensTextField
import com.metrolist.shared.ui.design.lens.LensTitle
import com.metrolist.shared.ui.design.lens.LensTopButton
import com.metrolist.shared.ui.design.lens.LensWaitingBar
import com.metrolist.shared.ui.design.lens.lensPanelColor
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.setText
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
    // A tap beside the window must not cut the singer off.
    LensPanelDialog(
        onDismissRequest = { if (role != PhoneMicRole.MICROPHONE) close() },
    ) {
        LensFloatingLayout(
            background = lensPanelColor(),
            top =
                if (role == PhoneMicRole.MICROPHONE) {
                    null
                } else {
                    { LensTopButton(MetrolistIcons.Outlined.Close, stringResource(Res.string.close), close) }
                },
            bottom =
                if (role == PhoneMicRole.NONE) {
                    null
                } else {
                    {
                        LensPill(
                            onClick = {
                                PhoneMic.stop()
                                if (!canSing) PhoneMicWindow.close()
                            },
                            large = true,
                            glass = true,
                            contentColor = MaterialTheme.colorScheme.error,
                        ) { Text(stringResource(Res.string.phone_mic_stop)) }
                    }
                },
        ) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (role == PhoneMicRole.MICROPHONE || LocalIsTv.current) {
                    // While singing, the room goes to the sound controls, and on a television to the code.
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        PhoneMicBadge(44.dp)
                        LensTitle(stringResource(Res.string.phone_mic_title))
                    }
                } else {
                    PhoneMicBadge(104.dp)
                    LensTitle(stringResource(Res.string.phone_mic_title))
                }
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
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneMicBadge(size: Dp) {
    Box(Modifier.size(size).background(lensAccentFill(), CircleShape), contentAlignment = Alignment.Center) {
        Icon(MetrolistIcons.Outlined.HandheldMic, null, Modifier.fillMaxSize(0.52f), tint = lensOnAccentFill())
    }
}

/** What the window says under its title. */
@Composable
private fun PhoneMicNote(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun PhoneMicMenu(
    canSing: Boolean,
    invite: String?,
    onSpeaker: () -> Unit,
    onScan: (() -> Unit)?,
    onSing: (String) -> Unit,
) {
    PhoneMicNote(stringResource(Res.string.phone_mic_description))
    if (canSing && invite != null) {
        LensPill(onClick = { onSing(invite) }, prominent = true, large = true) {
            Text(stringResource(Res.string.phone_mic_be_microphone))
        }
        return
    }
    LensPill(onClick = onSpeaker, prominent = true, large = true) {
        Text(stringResource(Res.string.phone_mic_be_speaker))
    }
    if (!canSing) return
    if (onScan != null) {
        Text(stringResource(Res.string.phone_mic_be_microphone), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleSmall)
        LensPill(onClick = onScan, large = true) {
            Text(stringResource(Res.string.jam_scan))
        }
    }
    val link = rememberTextFieldState()
    LensTextField(link, stringResource(Res.string.phone_mic_link_label))
    if (link.text.isNotBlank()) {
        LensPill(onClick = {
            onSing(link.text.toString())
        }, prominent = true, large = true) { Text(stringResource(Res.string.phone_mic_be_microphone)) }
    }
}

@Composable
private fun PhoneMicSpeakerPage(state: PhoneMicState) {
    val singer = state.connectedTo
    if (singer != null) {
        PhoneMicNote(stringResource(Res.string.phone_mic_singing_from, singer))
        PhoneMicNote(stringResource(Res.string.phone_mic_howl_hint))
        return
    }
    if (state.link.isEmpty()) return
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    var copied by remember(state.link) { mutableStateOf(false) }
    PhoneMicNote(stringResource(Res.string.phone_mic_share_hint))
    // Scanners need dark squares on a light border, whatever the theme is.
    Image(
        painter = rememberQrCodePainter(state.link),
        contentDescription = stringResource(Res.string.phone_mic_code_description),
        modifier = Modifier.background(Color.White, RoundedCornerShape(24.dp)).padding(20.dp).size(200.dp),
    )
    if (LocalIsTv.current) return
    LensPill(onClick = {
        val _ =
            scope.launch {
                copied = clipboard.setText(state.link)
            }
    }) { Text(stringResource(if (copied) Res.string.copied else Res.string.jam_copy_link)) }
}

@Composable
private fun PhoneMicSingerPage(state: PhoneMicState) {
    val speaker = state.connectedTo
    if (speaker == null) {
        PhoneMicNote(stringResource(Res.string.phone_mic_connecting))
        LensWaitingBar()
        return
    }
    PhoneMicNote(stringResource(Res.string.phone_mic_connected, speaker))
    LensCard(contentPadding = PaddingValues(16.dp)) { PhoneMicControls() }
    LensPill(onClick = {
        PhoneMic.setMuted(!state.muted)
    }, prominent = true, large = true) { Text(stringResource(if (state.muted) Res.string.phone_mic_unmute else Res.string.phone_mic_mute)) }
    PhoneMicNote(stringResource(Res.string.phone_mic_howl_hint))
    PhoneMicDelay(state)
}

@Composable
private fun PhoneMicDelay(state: PhoneMicState) {
    val delay = state.delayMs
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            when {
                state.measuring -> stringResource(Res.string.phone_mic_delay_measuring)
                delay == null -> stringResource(Res.string.phone_mic_delay_unheard)
                else -> stringResource(Res.string.phone_mic_delay, delay)
            },
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!state.measuring) {
            LensPill(onClick = PhoneMic::measureDelay) {
                Text(stringResource(Res.string.phone_mic_delay_measure))
            }
        }
    }
    if (!state.measuring && delay != null && delay > NOTICEABLE_DELAY_MS) {
        PhoneMicNote(stringResource(Res.string.phone_mic_delay_high))
    }
}

private const val NOTICEABLE_DELAY_MS = 80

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
