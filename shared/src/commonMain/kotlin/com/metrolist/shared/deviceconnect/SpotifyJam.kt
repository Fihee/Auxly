/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.Url
import io.ktor.http.decodeURLPart
import kotlinx.coroutines.flow.StateFlow

enum class SpotifyJamStep {
    IDLE,

    /** Explains the risk before Spotify's sign-in page opens. */
    WARNING,
    SIGN_IN,

    /** Shows whose account it is, because a browser can sign in to the wrong one by itself. */
    CONFIRM_ACCOUNT,
    CONNECTING,
    JOINED,
}

enum class SpotifyJamError {
    INVALID_LINK,
    NOT_ALLOWED,
    ENDED,
    REMOVED,
    SIGN_IN_EXPIRED,
    UNREACHABLE,
}

data class SpotifyJamTrack(
    val uri: String,
    val title: String = "",
    val artist: String = "",
    val artwork: String? = null,
)

data class SpotifyJamState(
    val step: SpotifyJamStep = SpotifyJamStep.IDLE,
    val error: SpotifyJamError? = null,
    val signedIn: Boolean = false,
    val accountName: String = "",
    val members: List<String> = emptyList(),
    val current: SpotifyJamTrack? = null,
    val upcoming: List<SpotifyJamTrack> = emptyList(),
    val isPlaying: Boolean = false,
    /** Whether Spotify refused the last button press. */
    val commandFailed: Boolean = false,
)

enum class SpotifyJamCommand { PLAY, PAUSE, NEXT, PREVIOUS }

/** Controls the music of a friend's Spotify Jam. Spotify's audio never plays on this device. */
interface SpotifyJamController {
    val state: StateFlow<SpotifyJamState>

    fun join(link: String)

    fun acceptWarning()

    fun signIn(sessionCookie: String)

    fun confirmAccount()

    fun retry()

    fun leave()

    /** Leaves the jam and forgets the Spotify account. */
    fun signOut()

    fun send(command: SpotifyJamCommand)

    suspend fun search(query: String): List<SpotifyJamTrack>

    suspend fun addToQueue(track: SpotifyJamTrack): Boolean
}

object SpotifyJams {
    /** Null where Auxly cannot join Spotify Jams, such as on iOS. */
    var controller by mutableStateOf<SpotifyJamController?>(null)
}

private val spotifyHosts = listOf("spotify.com", "spotify.link", "spotify.app.link")
private val invitation = Regex("socialsession[/:]([A-Za-z0-9_-]{8,128})")

internal fun isSpotifyUrl(value: String): Boolean {
    val url = runCatching { Url(value) }.getOrNull() ?: return false
    return url.protocol.name == "https" && url.user == null && url.port == 443 &&
        spotifyHosts.any { url.host == it || url.host.endsWith(".$it") }
}

/** Reads the join token from a full Jam link. Short links hide it until they are followed. */
internal fun spotifyJamToken(link: String): String? {
    val value = link.trim()
    if (!value.startsWith("spotify:socialsession:") && !isSpotifyUrl(value)) return null
    return invitation.find(runCatching { value.decodeURLPart() }.getOrDefault(value))?.groupValues?.get(1)
}
