@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.karaoke.mic

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.posix.AF_INET
import platform.posix.SOCK_DGRAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_RCVTIMEO
import platform.posix.bind
import platform.posix.getsockname
import platform.posix.recvfrom
import platform.posix.sendto
import platform.posix.setsockopt
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.timeval
import platform.posix.close as closeDescriptor

internal actual class UdpSocket {
    private val descriptor = socket(AF_INET, SOCK_DGRAM, 0)
    actual val port: Int

    init {
        check(descriptor >= 0)
        port =
            memScoped {
                val timeout =
                    alloc<timeval>().apply {
                        tv_sec = 0
                        tv_usec = 250_000
                    }
                setsockopt(descriptor, SOL_SOCKET, SO_RCVTIMEO, timeout.ptr, sizeOf<timeval>().convert())
                val address = alloc<sockaddr_in>()
                address.fill(ANY_ADDRESS, 0)
                val size = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
                val bound =
                    bind(descriptor, address.ptr.reinterpret(), size.value) == 0 &&
                        getsockname(descriptor, address.ptr.reinterpret(), size.ptr) == 0
                if (!bound) {
                    close()
                    error("No free UDP port")
                }
                address.sin_port.toInt().swapBytes()
            }
    }

    actual fun send(
        data: ByteArray,
        address: String,
        port: Int,
    ) = memScoped {
        val target = alloc<sockaddr_in>().apply { fill(address, port) }
        data.usePinned { pinned ->
            val _ =
                sendto(
                    descriptor,
                    pinned.addressOf(0),
                    data.size.convert(),
                    0,
                    target.ptr.reinterpret(),
                    sizeOf<sockaddr_in>().convert(),
                )
        }
    }

    actual fun receive(buffer: ByteArray): Datagram? =
        memScoped {
            val from = alloc<sockaddr_in>()
            val fromSize = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
            val size =
                buffer.usePinned { pinned ->
                    recvfrom(descriptor, pinned.addressOf(0), buffer.size.convert(), 0, from.ptr.reinterpret(), fromSize.ptr).toInt()
                }
            if (size <= 0) return@memScoped null
            // The address is in network order, so its first number is the lowest byte.
            val value = from.sin_addr.s_addr
            val address = (0..3).joinToString(".") { ((value shr (it * 8)) and 0xffu).toString() }
            Datagram(size, address, from.sin_port.toInt().swapBytes())
        }

    actual fun close() {
        closeDescriptor(descriptor)
    }

    private fun sockaddr_in.fill(
        address: String,
        port: Int,
    ) {
        sin_len = sizeOf<sockaddr_in>().convert()
        sin_family = AF_INET.convert()
        sin_port = port.swapBytes().convert()
        sin_addr.s_addr = address.split('.').foldIndexed(0u) { index, value, part -> value or (part.toUInt() shl (index * 8)) }
    }
}

private fun Int.swapBytes(): Int = (this and 0xff shl 8) or (this shr 8 and 0xff)

private const val ANY_ADDRESS = "0.0.0.0"
