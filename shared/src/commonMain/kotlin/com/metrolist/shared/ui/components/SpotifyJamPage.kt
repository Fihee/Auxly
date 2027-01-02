@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.deviceconnect.SpotifyJamCommand
import com.metrolist.shared.deviceconnect.SpotifyJamController
import com.metrolist.shared.deviceconnect.SpotifyJamError
import com.metrolist.shared.deviceconnect.SpotifyJamState
import com.metrolist.shared.deviceconnect.SpotifyJamStep
import com.metrolist.shared.deviceconnect.SpotifyJamTrack
import com.metrolist.shared.deviceconnect.SpotifyJams
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.jam_connecting
import com.metrolist.shared.generated.resources.jam_error_ended
import com.metrolist.shared.generated.resources.jam_error_removed
import com.metrolist.shared.generated.resources.jam_join
import com.metrolist.shared.generated.resources.jam_leave
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.pause
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.spotify_jam_account
import com.metrolist.shared.generated.resources.spotify_jam_account_question
import com.metrolist.shared.generated.resources.spotify_jam_added
import com.metrolist.shared.generated.resources.spotify_jam_command_failed
import com.metrolist.shared.generated.resources.spotify_jam_error_link
import com.metrolist.shared.generated.resources.spotify_jam_error_not_allowed
import com.metrolist.shared.generated.resources.spotify_jam_error_sign_in
import com.metrolist.shared.generated.resources.spotify_jam_error_unreachable
import com.metrolist.shared.generated.resources.spotify_jam_no_results
import com.metrolist.shared.generated.resources.spotify_jam_search
import com.metrolist.shared.generated.resources.spotify_jam_sign_out
import com.metrolist.shared.generated.resources.spotify_jam_title
import com.metrolist.shared.generated.resources.spotify_jam_waiting
import com.metrolist.shared.generated.resources.spotify_jam_warning
import com.metrolist.shared.generated.resources.spotify_jam_warning_accept
import com.metrolist.shared.generated.resources.spotify_jam_warning_scope
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val SEARCH_DELAY = 500.milliseconds

/** Spotify's own sign-in page. It passes on the session cookie. */
typealias SpotifyJamLogin = @Composable (onSessionCookie: (String) -> Unit, onDismiss: () -> Unit) -> Unit

/** Mount once at the root of each app that can join Spotify Jams. */
@Composable
fun SpotifyJamHost(
    controller: SpotifyJamController,
    login: SpotifyJamLogin,
) {
    DisposableEffect(controller) {
        SpotifyJams.controller = controller
        onDispose { if (SpotifyJams.controller === controller) SpotifyJams.controller = null }
    }
    val state by controller.state.collectAsState()
    if (state.step == SpotifyJamStep.SIGN_IN) login(controller::signIn, controller::leave)
}

@Composable
internal fun SpotifyJamPage(
    controller: SpotifyJamController,
    state: SpotifyJamState,
    cardColor: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (state.step) {
            SpotifyJamStep.IDLE -> {
                Unit
            }

            SpotifyJamStep.WARNING -> {
                JamCard(cardColor) {
                    SpotifyJamHeading()
                    Text(stringResource(Res.string.spotify_jam_warning), color = MaterialTheme.colorScheme.error)
                    JamNote(stringResource(Res.string.spotify_jam_warning_scope))
                    Button(
                        onClick = controller::acceptWarning,
                        modifier = Modifier.fillMaxWidth(),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.spotify_jam_warning_accept)) }
                    CancelButton(controller)
                }
            }

            SpotifyJamStep.CONFIRM_ACCOUNT -> {
                JamCard(cardColor) {
                    SpotifyJamHeading()
                    Text(stringResource(Res.string.spotify_jam_account, state.accountName), style = MaterialTheme.typography.titleMedium)
                    JamNote(stringResource(Res.string.spotify_jam_account_question))
                    Button(
                        onClick = controller::confirmAccount,
                        modifier = Modifier.fillMaxWidth(),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.jam_join)) }
                    StopButton(Res.string.spotify_jam_sign_out, controller::signOut)
                }
            }

            SpotifyJamStep.SIGN_IN, SpotifyJamStep.CONNECTING -> {
                JamCard(cardColor) {
                    SpotifyJamHeading()
                    JamNote(stringResource(Res.string.jam_connecting))
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                    CancelButton(controller)
                }
            }

            SpotifyJamStep.JOINED -> {
                PlaybackCard(controller, state, cardColor)
                SearchCard(controller, cardColor)
                UpcomingCard(state.upcoming, cardColor)
                StopButton(Res.string.jam_leave, controller::leave)
                StopButton(Res.string.spotify_jam_sign_out, controller::signOut)
            }
        }
    }
}

@Composable
internal fun SpotifyJamProblem(
    controller: SpotifyJamController,
    error: SpotifyJamError,
) {
    val message =
        when (error) {
            SpotifyJamError.INVALID_LINK -> Res.string.spotify_jam_error_link
            SpotifyJamError.NOT_ALLOWED -> Res.string.spotify_jam_error_not_allowed
            SpotifyJamError.ENDED -> Res.string.jam_error_ended
            SpotifyJamError.REMOVED -> Res.string.jam_error_removed
            SpotifyJamError.SIGN_IN_EXPIRED -> Res.string.spotify_jam_error_sign_in
            SpotifyJamError.UNREACHABLE -> Res.string.spotify_jam_error_unreachable
        }
    JamProblem(stringResource(message)) {
        if (error == SpotifyJamError.UNREACHABLE || error == SpotifyJamError.SIGN_IN_EXPIRED) {
            Button(onClick = controller::retry, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.retry)) }
        }
        if (error == SpotifyJamError.NOT_ALLOWED) StopButton(Res.string.spotify_jam_sign_out, controller::signOut)
    }
}

@Composable
private fun SpotifyJamHeading() = JamHeading(MetrolistIcons.Outlined.Group, stringResource(Res.string.spotify_jam_title))

@Composable
private fun CancelButton(controller: SpotifyJamController) {
    TextButton(onClick = controller::leave, modifier = Modifier.fillMaxWidth(), shapes = ButtonDefaults.shapes()) {
        Text(stringResource(Res.string.cancel))
    }
}

@Composable
private fun PlaybackCard(
    controller: SpotifyJamController,
    state: SpotifyJamState,
    color: Color,
) {
    JamCard(color) {
        SpotifyJamHeading()
        if (state.members.isNotEmpty()) JamNote(state.members.joinToString(", "))
        val current = state.current
        if (current == null) JamNote(stringResource(Res.string.spotify_jam_waiting)) else TrackRow(current, 64.dp)
        Row(
            Modifier.fillMaxWidth(),
            Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            Alignment.CenterVertically,
        ) {
            IconButton(onClick = { controller.send(SpotifyJamCommand.PREVIOUS) }, shapes = IconButtonDefaults.shapes()) {
                Icon(MetrolistIcons.Rounded.SkipPrevious, stringResource(Res.string.previous))
            }
            FilledIconButton(
                onClick = { controller.send(if (state.isPlaying) SpotifyJamCommand.PAUSE else SpotifyJamCommand.PLAY) },
                modifier = Modifier.size(56.dp),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    if (state.isPlaying) MetrolistIcons.Filled.Pause else MetrolistIcons.Filled.PlayArrow,
                    stringResource(if (state.isPlaying) Res.string.pause else Res.string.play),
                )
            }
            IconButton(onClick = { controller.send(SpotifyJamCommand.NEXT) }, shapes = IconButtonDefaults.shapes()) {
                Icon(MetrolistIcons.Rounded.SkipNext, stringResource(Res.string.next))
            }
        }
        if (state.commandFailed) {
            Text(
                stringResource(Res.string.spotify_jam_command_failed),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun SearchCard(
    controller: SpotifyJamController,
    color: Color,
) {
    val scope = rememberCoroutineScope()
    val query = rememberTextFieldState()
    var results by remember { mutableStateOf<List<SpotifyJamTrack>?>(null) }
    var added by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(controller) {
        snapshotFlow { query.text.toString().trim() }.collectLatest { text ->
            added = emptySet()
            if (text.isEmpty()) {
                results = null
                return@collectLatest
            }
            delay(SEARCH_DELAY)
            results =
                try {
                    controller.search(text)
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    emptyList()
                }
        }
    }
    JamCard(color) {
        OutlinedTextField(
            state = query,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(Res.string.spotify_jam_search)) },
            lineLimits = TextFieldLineLimits.SingleLine,
        )
        val found = results
        if (found != null && found.isEmpty()) JamNote(stringResource(Res.string.spotify_jam_no_results))
        found?.distinctBy { it.uri }?.forEach { track ->
            key(track.uri) {
                TrackRow(track) {
                    TextButton(
                        enabled = track.uri !in added,
                        onClick = { val _ = scope.launch { if (controller.addToQueue(track)) added += track.uri } },
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(if (track.uri in added) Res.string.spotify_jam_added else Res.string.add_to_queue)) }
                }
            }
        }
    }
}

@Composable
private fun UpcomingCard(
    tracks: List<SpotifyJamTrack>,
    color: Color,
) {
    if (tracks.isEmpty()) return
    JamCard(color) {
        Text(
            stringResource(Res.string.up_next),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        // Tracks whose name is still loading would only show an empty row.
        tracks.filter { it.title.isNotEmpty() }.forEach { TrackRow(it) }
    }
}

@Composable
private fun TrackRow(
    track: SpotifyJamTrack,
    coverSize: Dp = 44.dp,
    action: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(track.artwork, Modifier.size(coverSize), shape = RoundedCornerShape(8.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                track.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        action()
    }
}
