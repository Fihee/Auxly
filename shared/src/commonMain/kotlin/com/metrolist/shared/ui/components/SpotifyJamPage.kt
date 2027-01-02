@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.deviceconnect.SpotifyJamCommand
import com.metrolist.shared.deviceconnect.SpotifyJamController
import com.metrolist.shared.deviceconnect.SpotifyJamError
import com.metrolist.shared.deviceconnect.SpotifyJamState
import com.metrolist.shared.deviceconnect.SpotifyJamStep
import com.metrolist.shared.deviceconnect.SpotifyJamTrack
import com.metrolist.shared.deviceconnect.SpotifyJams
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_queue
import com.metrolist.shared.generated.resources.jam_connecting
import com.metrolist.shared.generated.resources.jam_error_ended
import com.metrolist.shared.generated.resources.jam_error_removed
import com.metrolist.shared.generated.resources.jam_join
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
import com.metrolist.shared.generated.resources.spotify_jam_waiting
import com.metrolist.shared.generated.resources.spotify_jam_warning
import com.metrolist.shared.generated.resources.spotify_jam_warning_accept
import com.metrolist.shared.generated.resources.spotify_jam_warning_scope
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.design.lens.LensGlassCard
import com.metrolist.shared.ui.design.lens.LensPill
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

/** The title and the button that leaves are part of the jam page around it. */
@Composable
internal fun SpotifyJamPage(
    controller: SpotifyJamController,
    state: SpotifyJamState,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (state.step) {
            SpotifyJamStep.IDLE -> {}

            SpotifyJamStep.WARNING -> {
                SpotifyJamCard {
                    Text(stringResource(Res.string.spotify_jam_warning), color = MaterialTheme.colorScheme.error)
                    JamNote(stringResource(Res.string.spotify_jam_warning_scope))
                    LensPill(onClick = controller::acceptWarning, prominent = true, large = true) {
                        Text(stringResource(Res.string.spotify_jam_warning_accept))
                    }
                }
            }

            SpotifyJamStep.CONFIRM_ACCOUNT -> {
                SpotifyJamCard {
                    Text(stringResource(Res.string.spotify_jam_account, state.accountName), style = MaterialTheme.typography.titleMedium)
                    JamNote(stringResource(Res.string.spotify_jam_account_question))
                    LensPill(onClick = controller::confirmAccount, prominent = true, large = true) {
                        Text(stringResource(Res.string.jam_join))
                    }
                    SignOutButton(controller)
                }
            }

            SpotifyJamStep.SIGN_IN, SpotifyJamStep.CONNECTING -> {
                SpotifyJamCard {
                    Text(stringResource(Res.string.jam_connecting), style = MaterialTheme.typography.titleMedium)
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                }
            }

            SpotifyJamStep.JOINED -> {
                JamColumns(
                    first = { Player(controller, state) },
                    second = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SearchCard(controller)
                            UpcomingCard(state.upcoming)
                            SignOutButton(controller)
                        }
                    },
                )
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
            LensPill(onClick = controller::retry, prominent = true) { Text(stringResource(Res.string.retry)) }
        }
        if (error == SpotifyJamError.NOT_ALLOWED) SignOutButton(controller)
    }
}

@Composable
private fun SpotifyJamCard(content: @Composable ColumnScope.() -> Unit) {
    LensGlassCard(contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun SignOutButton(controller: SpotifyJamController) {
    LensPill(onClick = controller::signOut, large = true) { Text(stringResource(Res.string.spotify_jam_sign_out)) }
}

@Composable
private fun Player(
    controller: SpotifyJamController,
    state: SpotifyJamState,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val current = state.current
        if (current == null) {
            JamNote(stringResource(Res.string.spotify_jam_waiting))
        } else {
            AsyncImage(
                current.artwork,
                Modifier.widthIn(max = 270.dp).fillMaxWidth().aspectRatio(1f),
                shape = RoundedCornerShape(22.dp),
            )
            Text(
                current.title,
                Modifier.padding(top = 14.dp),
                fontSize = 23.sp,
                lineHeight = 28.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            JamNote(current.artist)
        }
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            JamPlayerButton(MetrolistIcons.Rounded.FastRewind, stringResource(Res.string.previous)) {
                controller.send(SpotifyJamCommand.PREVIOUS)
            }
            JamPlayerButton(
                if (state.isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                stringResource(if (state.isPlaying) Res.string.pause else Res.string.play),
            ) { controller.send(if (state.isPlaying) SpotifyJamCommand.PAUSE else SpotifyJamCommand.PLAY) }
            JamPlayerButton(MetrolistIcons.Rounded.FastForward, stringResource(Res.string.next)) {
                controller.send(SpotifyJamCommand.NEXT)
            }
        }
        if (state.commandFailed) {
            Text(
                stringResource(Res.string.spotify_jam_command_failed),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
        if (state.members.isNotEmpty()) JamNote(state.members.joinToString(", "), textAlign = TextAlign.Center)
    }
}

@Composable
private fun SearchCard(controller: SpotifyJamController) {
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
    SpotifyJamCard {
        OutlinedTextField(
            state = query,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(Res.string.spotify_jam_search)) },
            lineLimits = TextFieldLineLimits.SingleLine,
            shape = RoundedCornerShape(14.dp),
        )
        val found = results
        if (found != null && found.isEmpty()) JamNote(stringResource(Res.string.spotify_jam_no_results))
        found?.distinctBy { it.uri }?.forEach { track ->
            key(track.uri) {
                TrackRow(track) {
                    LensPill(
                        onClick = {
                            if (track.uri !in
                                added
                            ) {
                                val _ = scope.launch { if (controller.addToQueue(track)) added += track.uri }
                            }
                        },
                    ) { Text(stringResource(if (track.uri in added) Res.string.spotify_jam_added else Res.string.add_to_queue)) }
                }
            }
        }
    }
}

@Composable
private fun UpcomingCard(tracks: List<SpotifyJamTrack>) {
    // Tracks whose name is still loading would only show an empty row.
    val named = tracks.filter { it.title.isNotEmpty() }
    if (named.isEmpty()) return
    Column {
        JamSection(stringResource(Res.string.up_next))
        SpotifyJamCard { named.forEach { TrackRow(it) } }
    }
}

@Composable
private fun TrackRow(
    track: SpotifyJamTrack,
    action: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(track.artwork, Modifier.size(44.dp), shape = RoundedCornerShape(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
