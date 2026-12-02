@file:OptIn(ExperimentalForeignApi::class, UnsafeNumber::class)

package com.mkonieczki.valerionremote.ios

import com.mkonieczki.valerionremote.net.ProjectorRefusedException
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UnsafeNumber
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.get
import kotlinx.cinterop.cValue
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.io.IOException
import platform.posix.AF_INET
import platform.posix.ECONNREFUSED
import platform.posix.EINPROGRESS
import platform.posix.EAGAIN
import platform.posix.EWOULDBLOCK
import platform.posix.F_GETFL
import platform.posix.F_SETFL
import platform.posix.INADDR_ANY
import platform.posix.IPPROTO_TCP
import platform.posix.IPPROTO_UDP
import platform.posix.O_NONBLOCK
import platform.posix.POLLOUT
import platform.posix.SOCK_DGRAM
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_BROADCAST
import platform.posix.SO_ERROR
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_RCVTIMEO
import platform.posix.close
import platform.posix.connect
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.getsockopt
import platform.posix.poll
import platform.posix.pollfd
import platform.posix.recv
import platform.posix.recvfrom
import platform.posix.SHUT_RDWR
import platform.posix.send
import platform.posix.shutdown
import platform.posix.sendto
import platform.posix.setsockopt
import platform.posix.sockaddr
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.timeval

// Plain BSD sockets for the iPhone, used the way the Android app uses java.net: blocking calls on
// Dispatchers.IO with short receive timeouts so loops can notice cancellation. (Ktor's sockets
// never delivered the projector's search replies in the iOS Simulator, 2026-10-26.)

private fun swap16(port: Int): UShort = (((port and 0xff) shl 8) or ((port shr 8) and 0xff)).toUShort()

private fun sockaddr_in.set(ip: String?, port: Int) {
    sin_len = sizeOf<sockaddr_in>().convert()
    sin_family = AF_INET.convert()
    sin_port = swap16(port)
    if (ip == null) {
        sin_addr.s_addr = INADDR_ANY
    } else {
        // In memory, network order: the address's first byte first (arm64 is little-endian).
        val parts = ip.split('.').map { it.toIntOrNull() ?: -1 }
        if (parts.size != 4 || parts.any { it !in 0..255 }) throw IOException("Not an IPv4 address: $ip")
        sin_addr.s_addr = (parts[0] or (parts[1] shl 8) or (parts[2] shl 16) or (parts[3] shl 24)).toUInt()
    }
}

private fun setReceiveTimeout(fd: Int, ms: Int) {
    val tv = cValue<timeval> {
        tv_sec = (ms / 1000).convert()
        tv_usec = ((ms % 1000) * 1000).convert()
    }
    memScoped {
        setsockopt(fd, SOL_SOCKET, SO_RCVTIMEO, tv.ptr, sizeOf<timeval>().convert())
    }
}

private fun timedOut(): Boolean = errno == EAGAIN || errno == EWOULDBLOCK

/** A UDP socket with broadcast on, bound to an ephemeral port. */
class UdpSocket(receiveTimeoutMs: Int) {
    private val fd = socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP)

    init {
        if (fd < 0) throw IOException("Can't open a UDP socket (errno $errno)")
        memScoped {
            val on = alloc<platform.posix.int32_tVar>().apply { value = 1 }
            setsockopt(fd, SOL_SOCKET, SO_BROADCAST, on.ptr, sizeOf<platform.posix.int32_tVar>().convert())
        }
        setReceiveTimeout(fd, receiveTimeoutMs)
    }

    fun send(bytes: ByteArray, ip: String, port: Int) {
        memScoped {
            val addr = alloc<sockaddr_in>().apply { set(ip, port) }
            val sent = bytes.usePinned {
                sendto(fd, it.addressOf(0), bytes.size.convert(), 0, addr.ptr.reinterpret<sockaddr>(), sizeOf<sockaddr_in>().convert())
            }
            if (sent < 0) throw IOException("UDP send failed (errno $errno)")
        }
    }

    /** One datagram as (sender IP, bytes), or null if none arrived within the receive timeout. */
    fun receive(): Pair<String, ByteArray>? = memScoped {
        val buffer = allocArray<ByteVar>(1024)
        val from = alloc<sockaddr_in>()
        val fromLen = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
        val n = recvfrom(fd, buffer, 1024u, 0, from.ptr.reinterpret(), fromLen.ptr)
        if (n < 0) {
            if (timedOut()) return@memScoped null
            throw IOException("UDP receive failed (errno $errno)")
        }
        val a = from.sin_addr.s_addr.toInt()
        val ip = "${a and 0xff}.${(a shr 8) and 0xff}.${(a shr 16) and 0xff}.${(a ushr 24) and 0xff}"
        ip to ByteArray(n.toInt()) { buffer[it] }
    }

    fun close() {
        platform.posix.close(fd)
    }
}

/** A TCP connection. [read] returns a byte (0..255), -1 at end of stream (or once shut down), or [TIMED_OUT]. */
class TcpSocket private constructor(private val fd: Int) {
    @kotlin.concurrent.Volatile
    private var closed = false

    fun setReceiveTimeout(ms: Int) = setReceiveTimeout(fd, ms)

    fun read(): Int = memScoped {
        val b = alloc<ByteVar>()
        val n = recv(fd, b.ptr, 1u, 0)
        when {
            n > 0 -> b.value.toInt() and 0xff
            n == 0L -> -1
            closed -> -1
            timedOut() -> TIMED_OUT
            else -> throw IOException("Connection lost (errno $errno)")
        }
    }

    fun write(bytes: ByteArray) {
        var offset = 0
        bytes.usePinned { pinned ->
            while (offset < bytes.size) {
                val n = send(fd, pinned.addressOf(offset), (bytes.size - offset).convert(), 0)
                if (n <= 0) throw IOException("Write failed (errno $errno)")
                offset += n.toInt()
            }
        }
    }

    /**
     * Ends the connection and wakes a [read] blocked on it, but keeps the descriptor: only its owner
     * (the one thread reading it) [release]s it, so no read can land on a reused descriptor number.
     */
    fun shutdown() {
        closed = true
        platform.posix.shutdown(fd, SHUT_RDWR)
    }

    /** Closes the descriptor. Once, by the socket's owner. */
    fun release() {
        if (released) return
        released = true
        closed = true
        platform.posix.close(fd)
    }

    @kotlin.concurrent.Volatile
    private var released = false

    companion object {
        const val TIMED_OUT = -2

        /** Connects within [timeoutMs], or throws IOException. */
        fun connect(ip: String, port: Int, timeoutMs: Int): TcpSocket {
            val fd = socket(AF_INET, SOCK_STREAM, IPPROTO_TCP)
            if (fd < 0) throw IOException("Can't open a TCP socket (errno $errno)")
            try {
                memScoped {
                    val on = alloc<platform.posix.int32_tVar>().apply { value = 1 }
                    // A write to a socket the projector has closed must fail, not kill the app.
                    setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, on.ptr, sizeOf<platform.posix.int32_tVar>().convert())
                    val addr = alloc<sockaddr_in>().apply { set(ip, port) }
                    val flags = fcntl(fd, F_GETFL, 0)
                    fcntl(fd, F_SETFL, flags or O_NONBLOCK)
                    val result = connect(fd, addr.ptr.reinterpret(), sizeOf<sockaddr_in>().convert())
                    if (result != 0) {
                        val connectErrno = errno
                        // Refused (RST): something is awake there but not listening on the AWOL Link port.
                        if (connectErrno == ECONNREFUSED) throw ProjectorRefusedException()
                        if (connectErrno != EINPROGRESS) throw IOException("Can't connect to $ip (errno $connectErrno)")
                        val p = alloc<pollfd>().apply { this.fd = fd; events = POLLOUT.convert() }
                        val ready = poll(p.ptr, 1u, timeoutMs)
                        if (ready <= 0) throw IOException("Connecting to $ip timed out")
                        val err = alloc<platform.posix.int32_tVar>()
                        val len = alloc<socklen_tVar>().apply { value = sizeOf<platform.posix.int32_tVar>().convert() }
                        getsockopt(fd, SOL_SOCKET, SO_ERROR, err.ptr, len.ptr)
                        if (err.value == ECONNREFUSED) throw ProjectorRefusedException()
                        if (err.value != 0) throw IOException("Can't connect to $ip (error ${err.value})")
                    }
                    fcntl(fd, F_SETFL, flags)
                }
                return TcpSocket(fd)
            } catch (e: Throwable) {
                platform.posix.close(fd)
                throw e
            }
        }
    }
}
