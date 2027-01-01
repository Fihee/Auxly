package com.metrolist.shared.karaoke.mic

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException

internal actual class UdpSocket {
    private val socket =
        DatagramSocket(InetSocketAddress(InetAddress.getByAddress(ByteArray(4)), 0)).apply {
            soTimeout = 250
            // Wi-Fi sends voice traffic ahead of downloads.
            runCatching { trafficClass = 0xB8 }
        }
    actual val port: Int = socket.localPort

    actual fun send(
        data: ByteArray,
        address: String,
        port: Int,
    ) = socket.send(DatagramPacket(data, data.size, ipv4(address), port))

    actual fun receive(buffer: ByteArray): Datagram? {
        val packet = DatagramPacket(buffer, buffer.size)
        try {
            socket.receive(packet)
        } catch (_: SocketTimeoutException) {
            return null
        }
        val address = packet.address as? Inet4Address ?: return null
        return Datagram(packet.length, checkNotNull(address.hostAddress), packet.port)
    }

    actual fun close() = socket.close()

    private fun ipv4(address: String): InetAddress = InetAddress.getByAddress(address.split('.').map { it.toInt().toByte() }.toByteArray())
}
