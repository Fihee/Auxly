/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.concurrent.Volatile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

enum class JamRole { NONE, HOST, GUEST }

enum class JamError {
    INVALID_LINK,
    NO_NETWORK,
    START_FAILED,
    ROOM_ACTIVE,
    UNREACHABLE,
    DECLINED,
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
    /** Devices that found this jam nearby and wait for the host to let them in. */
    val requests: List<JamRequest> = emptyList(),
    /** The host this guest is waiting for, or null when it is not waiting to be let in. */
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

/** Everything a guest needs to reach and authenticate one jam. [secret] lives only as long as the jam. */
internal class JamInvite(
    val hostId: String,
    val port: Int,
    val addresses: List<String>,
    val secret: ByteArray,
) {
    @OptIn(ExperimentalEncodingApi::class)
    fun toLink(): String {
        val bytes =
            byteArrayOf(JAM_INVITE_VERSION, (port shr 8).toByte(), port.toByte(), addresses.size.toByte()) +
                addresses.flatMap { address -> address.split('.').map { it.toInt().toByte() } } +
                secret + hostId.encodeToByteArray()
        return JAM_LINK_PREFIX + jamBase64.encode(bytes)
    }

    companion object {
        @OptIn(ExperimentalEncodingApi::class)
        fun parse(link: String): JamInvite? {
            if (!isJamLink(link)) return null
            val bytes =
                runCatching { jamBase64.decode(link.trim().substring(JAM_LINK_PREFIX.length)) }.getOrNull() ?: return null
            if (bytes.size < JAM_HEADER_BYTES || bytes[0] != JAM_INVITE_VERSION) return null
            val port = (bytes[1].toInt() and 0xff shl 8) or (bytes[2].toInt() and 0xff)
            val addressCount = bytes[3].toInt()
            val secretStart = JAM_HEADER_BYTES + addressCount * 4
            val idStart = secretStart + JAM_SECRET_BYTES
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
    val ended = MutableStateFlow(false)
}

/** One attempt to be let into a jam without its code. */
internal class JamKnock(
    val jam: NearbyJam,
) {
    val invite = CompletableDeferred<JamInvite?>()

    @Volatile var error = JamError.UNREACHABLE
        private set

    fun refuse(reason: JamError) {
        if (!invite.isCompleted) error = reason
        val _ = invite.complete(null)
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
private const val JAM_INVITE_VERSION: Byte = 1
private const val JAM_HEADER_BYTES = 4
private const val MAX_JAM_ADDRESSES = 4

@OptIn(ExperimentalEncodingApi::class)
internal val jamBase64 = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)
