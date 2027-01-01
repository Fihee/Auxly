package com.metrolist.shared.karaoke.mic

import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.deviceconnect.isDeviceConnectLanHost
import com.metrolist.shared.deviceconnect.jamBase64
import kotlin.io.encoding.ExperimentalEncodingApi

internal const val MIC_RATE = 48_000

/** 5 ms of voice, sent as one datagram. */
internal const val MIC_FRAMES = 240

fun isPhoneMicLink(value: String): Boolean = value.trim().startsWith(LINK_PREFIX, ignoreCase = true)

/** Everything a phone needs to reach one speaker. [secret] lives only as long as the speaker waits for a microphone. */
internal class PhoneMicInvite(
    val port: Int,
    val addresses: List<String>,
    val secret: ByteArray,
) {
    @OptIn(ExperimentalEncodingApi::class)
    fun toLink(): String =
        LINK_PREFIX +
            jamBase64.encode(
                byteArrayOf(VERSION, (port shr 8).toByte(), port.toByte(), addresses.size.toByte()) +
                    addresses.flatMap { address -> address.split('.').map { it.toInt().toByte() } } + secret,
            )

    companion object {
        @OptIn(ExperimentalEncodingApi::class)
        fun parse(link: String): PhoneMicInvite? {
            if (!isPhoneMicLink(link)) return null
            val bytes = runCatching { jamBase64.decode(link.trim().substring(LINK_PREFIX.length)) }.getOrNull() ?: return null
            if (bytes.size < HEADER_BYTES || bytes[0] != VERSION) return null
            val port = (bytes[1].toInt() and 0xff shl 8) or (bytes[2].toInt() and 0xff)
            val count = bytes[3].toInt()
            val secretStart = HEADER_BYTES + count * 4
            if (port == 0 || count !in 1..MAX_ADDRESSES || bytes.size != secretStart + MIC_SECRET_BYTES) return null
            val addresses =
                List(count) { index ->
                    val start = HEADER_BYTES + index * 4
                    (start until start + 4).joinToString(".") { (bytes[it].toInt() and 0xff).toString() }
                }
            if (!addresses.all(::isDeviceConnectLanHost)) return null
            return PhoneMicInvite(port, addresses, bytes.copyOfRange(secretStart, bytes.size))
        }
    }
}

internal enum class MicPacketType { HELLO, VOICE, BYE, STATUS, REFUSED, HOST_BYE }

internal class MicPacket(
    val type: MicPacketType,
    val counter: Long,
    val content: ByteArray,
)

/**
 * Seals the packets of one connection. A datagram is its type, the connection's salt, a counter and the sealed content.
 * The phone picks a new salt for every connection. Each type counts for itself, and only the host sends STATUS, REFUSED and
 * HOST_BYE, so an IV never repeats for a key.
 */
internal class MicCipher(
    secret: ByteArray,
    val salt: ByteArray,
) {
    private val key = DeviceCrypto.hkdfSha256(secret, salt, KEY_INFO)

    fun seal(
        type: MicPacketType,
        counter: Long,
        content: ByteArray,
    ): ByteArray {
        val header = byteArrayOf(type.ordinal.toByte()) + salt + ByteArray(8) { (counter ushr (56 - it * 8)).toByte() }
        return header + DeviceCrypto.aesGcmEncrypt(key, content, header, iv(header))
    }

    /** Null unless [data] was sealed with this connection's key. */
    fun open(
        data: ByteArray,
        size: Int,
    ): MicPacket? {
        if (size < PACKET_HEADER_BYTES) return null
        val type = MicPacketType.entries.getOrNull(data[0].toInt()) ?: return null
        val header = data.copyOf(PACKET_HEADER_BYTES)
        val content =
            runCatching {
                DeviceCrypto.aesGcmDecrypt(key, iv(header) + data.copyOfRange(PACKET_HEADER_BYTES, size), header)
            }.getOrNull() ?: return null
        var counter = 0L
        for (index in 1 + MIC_SALT_BYTES until PACKET_HEADER_BYTES) counter = (counter shl 8) or (data[index].toLong() and 0xff)
        return MicPacket(type, counter, content)
    }

    private fun iv(header: ByteArray): ByteArray =
        byteArrayOf(header[0], 0, 0, 0) + header.copyOfRange(1 + MIC_SALT_BYTES, PACKET_HEADER_BYTES)

    companion object {
        fun saltOf(
            data: ByteArray,
            size: Int,
        ): ByteArray? = if (size < PACKET_HEADER_BYTES) null else data.copyOfRange(1, 1 + MIC_SALT_BYTES)
    }
}

internal const val MIC_SECRET_BYTES = 16
internal const val MIC_SALT_BYTES = 8
private const val LINK_PREFIX = "metrolist://mic/"
private const val VERSION: Byte = 1
private const val HEADER_BYTES = 4
private const val MAX_ADDRESSES = 4
private const val PACKET_HEADER_BYTES = 1 + MIC_SALT_BYTES + 8
private val KEY_INFO = "auxly-phone-mic".encodeToByteArray()
