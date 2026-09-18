package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

private const val LISTEN_POLL_TIMEOUT_MS = 500

class ProjectorConnection(private val scope: CoroutineScope) {
    // Written from connect(), read from send() and the listener thread — which may be
    // different threads in the Dispatchers.IO pool, so writes must be visible across them.
    @Volatile private var socket: DatagramSocket? = null
    @Volatile private var targetAddress: InetAddress? = null
    @Volatile private var targetPort: Int = AwolCommands.PORT

    private val _responses = MutableSharedFlow<AwolResponse>(extraBufferCapacity = 32)
    val responses: SharedFlow<AwolResponse> = _responses

    // Guards connect() so two concurrent callers (e.g. a user tap racing the init
    // auto-reconnect) can't interleave: without this, one socket's reference could be
    // overwritten while its listener is still looping, leaking that socket and thread for
    // the life of the process.
    private val connectMutex = Mutex()

    suspend fun connect(ipAddress: String, port: Int = AwolCommands.PORT) = withContext(Dispatchers.IO) {
        connectMutex.withLock {
            socket?.close()
            val newSocket = DatagramSocket()
            newSocket.soTimeout = LISTEN_POLL_TIMEOUT_MS
            // Resolve the address and publish it before the socket. If getByName() throws,
            // this leaves the previous connection's socket/targetAddress pair intact rather
            // than a new socket paired with the old target (or a nulled target with no
            // listener to notice).
            val resolvedAddress = InetAddress.getByName(ipAddress)
            targetAddress = resolvedAddress
            targetPort = port
            socket = newSocket
            scope.launch(Dispatchers.IO) { listen(newSocket) }
        }
    }

    suspend fun send(command: AwolCommand) = withContext(Dispatchers.IO) {
        // IOException, not IllegalStateException: callers guard sends with catch(IOException)
        // and a background-thread crash is far worse than a "can't reach projector" message.
        val address = targetAddress ?: throw IOException("Not connected")
        val bytes = command.code.toByteArray(Charsets.US_ASCII)
        socket?.send(DatagramPacket(bytes, bytes.size, address, targetPort))
    }

    private fun listen(activeSocket: DatagramSocket) {
        val buffer = ByteArray(1024)
        try {
            while (scope.isActive && !activeSocket.isClosed) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    activeSocket.receive(packet)
                } catch (e: SocketTimeoutException) {
                    // Nothing arrived this interval. The poll timeout exists so this loop
                    // re-checks scope.isActive: closing the socket is otherwise the only way
                    // to unblock receive(), so without it a cancelled scope would leak this
                    // thread and its socket for the life of the process.
                    continue
                } catch (e: Exception) {
                    break
                }
                val text = String(packet.data, 0, packet.length, Charsets.US_ASCII)
                _responses.tryEmit(AwolResponseParser.parse(text))
            }
        } finally {
            activeSocket.close()
        }
    }

    fun disconnect() {
        socket?.close()
        socket = null
        targetAddress = null
    }
}
