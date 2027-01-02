/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.ktor.http.Url
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

enum class JamRole { NONE, HOST, GUEST }

enum class JamError {
    INVALID_LINK,

    /** A newer version of the app made the link. */
    UPDATE_NEEDED,
    NO_NETWORK,
    START_FAILED,
    ROOM_ACTIVE,
    UNREACHABLE,
    DECLINED,
    REMOVED,
    ENDED,
}

data class JamState(
    val role: JamRole = JamRole.NONE,
    /** What the QR code holds. Blank unless this device hosts the jam. */
    val link: String = "",
    val hostId: String = "",
    /** Whether a guest currently controls the host. */
    val connected: Boolean = false,
    val error: JamError? = null,
    /** Devices that wait for the host to let them in. Empty unless the host chose to be asked. */
    val requests: List<JamRequest> = emptyList(),
    /** The host this guest asked to be let in by, blank when its name is unknown, or null when it is not asking. */
    val waitingFor: String? = null,
    /** Matches [JamRequest.code] on the host, so that people can tell who is asking. */
    val code: String = "",
)

data class JamRequest(
    val id: String,
    val name: String,
    val code: String,
)

/** A jam that another device on this network advertises. */
data class NearbyJam(
    val hostId: String,
    val name: String,
    val host: String,
    val port: Int,
    internal val serviceName: String = "",
)

fun isJamLink(value: String): Boolean = value.trim().startsWith(JAM_LINK_PREFIX, ignoreCase = true)

/**
 * Everything a guest needs to reach and authenticate one jam. [secret] lives only as long as the jam. It is empty when the
 * host wants to be asked first, and then the guest asks like someone who found the jam nearby.
 */
internal class JamInvite(
    val hostId: String,
    val port: Int,
    val addresses: List<String>,
    val secret: ByteArray,
) {
    val needsApproval: Boolean get() = secret.isEmpty()

    @OptIn(ExperimentalEncodingApi::class)
    fun toLink(): String {
        val version = if (needsApproval) JAM_REQUEST_VERSION else JAM_INVITE_VERSION
        val bytes =
            byteArrayOf(version, (port shr 8).toByte(), port.toByte(), addresses.size.toByte()) +
                addresses.flatMap { address -> address.split('.').map { it.toInt().toByte() } } +
                secret + hostId.encodeToByteArray()
        return JAM_LINK_PREFIX + jamBase64.encode(bytes)
    }

    companion object {
        /** Finds the link in [text], because people often copy the whole message around it. */
        @OptIn(ExperimentalEncodingApi::class)
        private fun payload(text: String): ByteArray? {
            val code = jamLinkPattern.find(text)?.groupValues?.get(1) ?: return null
            return runCatching { jamBase64.decode(code) }.getOrNull()
        }

        fun isFromNewerVersion(text: String): Boolean = (payload(text)?.firstOrNull() ?: return false) > JAM_REQUEST_VERSION

        fun parse(link: String): JamInvite? {
            val bytes = payload(link) ?: return null
            if (bytes.size < JAM_HEADER_BYTES) return null
            val secretBytes =
                when (bytes[0]) {
                    JAM_INVITE_VERSION -> JAM_SECRET_BYTES
                    JAM_REQUEST_VERSION -> 0
                    else -> return null
                }
            val port = (bytes[1].toInt() and 0xff shl 8) or (bytes[2].toInt() and 0xff)
            val addressCount = bytes[3].toInt()
            val secretStart = JAM_HEADER_BYTES + addressCount * 4
            val idStart = secretStart + secretBytes
            if (port == 0 || addressCount !in 1..MAX_JAM_ADDRESSES || bytes.size <= idStart) return null
            val addresses =
                List(addressCount) { index ->
                    val start = JAM_HEADER_BYTES + index * 4
                    (start until start + 4).joinToString(".") { (bytes[it].toInt() and 0xff).toString() }
                }
            val hostId = bytes.decodeToString(idStart)
            if (addresses.any { !isDeviceConnectLanHost(it) } || !isValidDeviceId(hostId)) return null
            return JamInvite(hostId, port, addresses, bytes.copyOfRange(secretStart, idStart))
        }
    }
}

/** One guest's stay in a jam. */
internal class JamVisit(
    val invite: JamInvite,
) {
    /** Why the host ended this stay, or null while it lasts. */
    val ended = MutableStateFlow<JamError?>(null)
}

/** One attempt to be let into a jam without its code. */
internal class JamKnock(
    val jam: NearbyJam,
    val addresses: List<String> = listOf(jam.host),
) {
    val invite = CompletableDeferred<JamInvite?>()

    @Volatile var error = JamError.UNREACHABLE
        private set

    fun refuse(reason: JamError) {
        if (!invite.isCompleted) error = reason
        val _ = invite.complete(null)
    }
}

/** A music app whose own jams only that app can join. */
internal enum class OtherJamApp(
    private vararg val domains: String,
) {
    APPLE_MUSIC("apple.com", "apple.co"),
    SPOTIFY("spotify.com", "spotify.link"),
    ;

    companion object {
        /** The app that [link] belongs to, and the web link that opens it there. */
        fun of(link: String): Pair<OtherJamApp, String>? {
            val url = Regex("https://[^\\s]+", RegexOption.IGNORE_CASE).find(link)?.value ?: return null
            val host = runCatching { Url(url).host.lowercase() }.getOrNull() ?: return null
            val app = entries.firstOrNull { app -> app.domains.any { host == it || host.endsWith(".$it") } } ?: return null
            return app to url
        }
    }
}

/** Opens the jam window from anywhere in the app, including links and scanned codes. */
object JamWindow {
    var visible by mutableStateOf(false)
        private set

    /** An invitation that waits for the user to confirm joining. */
    var invite by mutableStateOf<String?>(null)
        private set

    fun open() {
        visible = true
    }

    /** Returns whether [link] is a jam invitation. */
    fun offer(link: String?): Boolean {
        if (link == null || !isJamLink(link)) return false
        invite = link.trim()
        visible = true
        return true
    }

    fun clearInvite() {
        invite = null
    }

    fun close() {
        visible = false
        invite = null
    }
}

/** Prefers home and hotspot ranges, because other private ranges often belong to a mobile carrier or a VPN. */
internal fun jamAddresses(addresses: Set<String>): List<String> =
    addresses
        .filter { ':' !in it && isDeviceConnectLanHost(it) }
        .sortedWith(
            compareBy(
                {
                    when {
                        it.startsWith("192.168.") -> 0
                        it.startsWith("10.") -> 1
                        it.startsWith("172.") -> 2
                        else -> 3
                    }
                },
                { it },
            ),
        ).take(MAX_JAM_ADDRESSES)

/** Tries the address on the guest's own network first. */
internal fun JamInvite.reachableOrder(localAddresses: Set<String>): List<String> {
    val networks = localAddresses.map { it.substringBeforeLast('.') }
    return addresses.sortedBy { if (it.substringBeforeLast('.') in networks) 0 else 1 }
}

/**
 * What a guest may ask of the host, or null when the command is the host's alone. A guest who plays a song adds it to the
 * shared queue instead of replacing everyone's music.
 */
internal fun jamGuestCommand(command: DcPlaybackCommand): DcPlaybackCommand? =
    when (command.action) {
        DcPlaybackAction.PLAY, DcPlaybackAction.PAUSE -> {
            DcPlaybackCommand(command.action)
        }

        DcPlaybackAction.NEXT, DcPlaybackAction.PREVIOUS -> {
            DcPlaybackCommand(command.action, startPlaying = command.startPlaying)
        }

        DcPlaybackAction.SELECT -> {
            DcPlaybackCommand(command.action, index = command.index, startPlaying = command.startPlaying)
        }

        DcPlaybackAction.ADD, DcPlaybackAction.PLAY_NEXT -> {
            DcPlaybackCommand(
                command.action,
                songs = command.songs,
                preventDuplicates = command.preventDuplicates,
                addBeforeUpcoming = command.addBeforeUpcoming,
            )
        }

        DcPlaybackAction.REMOVE -> {
            DcPlaybackCommand(
                command.action,
                index = command.index,
                indices = command.indices,
                advanceCurrentToSuccessor = command.advanceCurrentToSuccessor,
                successorIndex = command.successorIndex,
                expectedTrackRevision = command.expectedTrackRevision,
            )
        }

        DcPlaybackAction.MOVE -> {
            DcPlaybackCommand(command.action, index = command.index, toIndex = command.toIndex)
        }

        DcPlaybackAction.REORDER -> {
            DcPlaybackCommand(command.action, order = command.order)
        }

        // Undoes a removal.
        DcPlaybackAction.RESTORE_QUEUE -> {
            DcPlaybackCommand(
                command.action,
                queue = command.queue,
                indices = command.indices,
                startPlaying = command.startPlaying,
                preserveCurrentTrack = command.preserveCurrentTrack,
            )
        }

        DcPlaybackAction.SHUFFLE -> {
            DcPlaybackCommand(command.action, enabled = command.enabled)
        }

        DcPlaybackAction.REPEAT -> {
            DcPlaybackCommand(command.action, repeatMode = command.repeatMode)
        }

        DcPlaybackAction.REPLACE_QUEUE -> {
            command.songs.getOrNull(command.index)?.let { DcPlaybackCommand(DcPlaybackAction.ADD, songs = listOf(it)) }
        }

        else -> {
            null
        }
    }

internal const val JAM_SECRET_BYTES = 16
internal const val PROOF_JAM_JOIN = "jam-join"
internal const val PROOF_JAM_ACCEPT = "jam-accept"
private const val JAM_LINK_PREFIX = "metrolist://jam/"
private val jamLinkPattern = Regex(JAM_LINK_PREFIX + "([A-Za-z0-9_-]+)", RegexOption.IGNORE_CASE)
private const val JAM_INVITE_VERSION: Byte = 1
private const val JAM_REQUEST_VERSION: Byte = 2
private const val JAM_HEADER_BYTES = 4
private const val MAX_JAM_ADDRESSES = 4

@OptIn(ExperimentalEncodingApi::class)
internal val jamBase64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
