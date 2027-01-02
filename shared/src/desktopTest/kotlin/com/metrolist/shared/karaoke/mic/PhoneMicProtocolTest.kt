package com.metrolist.shared.karaoke.mic

import com.metrolist.shared.deviceconnect.DeviceCrypto
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Runs both ends over real sockets, since every platform must speak the same protocol. */
class PhoneMicProtocolTest {
    private val secret = DeviceCrypto.secureRandomBytes(MIC_SECRET_BYTES)

    @Test
    fun linkKeepsWhatThePhoneNeeds() {
        val parsed = checkNotNull(PhoneMicInvite.parse(PhoneMicInvite(54_321, listOf("192.168.1.20", "10.0.0.4"), secret).toLink()))
        assertEquals(54_321, parsed.port)
        assertEquals(listOf("192.168.1.20", "10.0.0.4"), parsed.addresses)
        assertContentEquals(secret, parsed.secret)
        assertNull(PhoneMicInvite.parse(PhoneMicInvite(54_321, listOf("8.8.8.8"), secret).toLink()))
    }

    @Test
    fun speakerPlaysOnlyTheInvitedVoiceAndOnlyOnce() {
        val output = RecordingOutput()
        val names = mutableListOf<String?>()
        val socket = UdpSocket()
        val session = SpeakerSession(socket, secret, "TV", { output }) { synchronized(names) { names += it } }
        session.start {}
        val phone = UdpSocket()
        val cipher = MicCipher(secret, ByteArray(MIC_SALT_BYTES) { 1 })
        val stranger = MicCipher(DeviceCrypto.secureRandomBytes(MIC_SECRET_BYTES), ByteArray(MIC_SALT_BYTES) { 2 })
        val buffer = ByteArray(1_024)
        try {
            phone.send(stranger.seal(MicPacketType.HELLO, 0, "Stranger".encodeToByteArray()), LOOPBACK, socket.port)
            val hello = cipher.seal(MicPacketType.HELLO, 0, "Phone".encodeToByteArray())
            phone.send(hello, LOOPBACK, socket.port)
            val reply = checkNotNull(phone.receive(buffer))
            val status = checkNotNull(cipher.open(buffer, reply.size))
            assertEquals(MicPacketType.STATUS, status.type)
            assertEquals("TV", status.content.decodeToString())

            val voice = cipher.seal(MicPacketType.VOICE, 0, ByteArray(MIC_FRAMES * 2) { if (it % 2 == 0) 0x34 else 0x12 })
            phone.send(voice, LOOPBACK, socket.port)
            phone.send(voice, LOOPBACK, socket.port)
            phone.send(stranger.seal(MicPacketType.VOICE, 1, ByteArray(MIC_FRAMES * 2)), LOOPBACK, socket.port)
            phone.send(cipher.seal(MicPacketType.VOICE, 1, ByteArray(MIC_FRAMES * 2)), LOOPBACK, socket.port)
            phone.send(cipher.seal(MicPacketType.BYE, 0, ByteArray(0)), LOOPBACK, socket.port)
            waitUntil { output.closed }
            assertEquals(2, output.packets.size)
            assertTrue(output.packets.first().all { it == 0x1234.toShort() })

            // A recorded connection must not open again.
            phone.send(hello, LOOPBACK, socket.port)
            assertNull(phone.receive(buffer))
            assertEquals(listOf("Phone", null), synchronized(names) { names.toList() })
        } finally {
            session.stop()
            phone.close()
        }
    }

    private class RecordingOutput : VoiceOutput {
        val packets = mutableListOf<ShortArray>()

        @Volatile var closed = false
        override val gaps = 0
        override val failed = false

        override fun setCushion(frames: Int) = Unit

        override fun push(samples: ShortArray) {
            packets += samples
        }

        override fun close() {
            closed = true
        }
    }

    private fun waitUntil(condition: () -> Boolean) {
        repeat(200) {
            if (condition()) return
            Thread.sleep(10)
        }
        error("Timed out")
    }

    private companion object {
        const val LOOPBACK = "127.0.0.1"
    }
}
