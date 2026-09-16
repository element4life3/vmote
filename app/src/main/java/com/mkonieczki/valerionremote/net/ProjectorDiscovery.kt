package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveredProjector(val ipAddress: String, val rawResponse: String)

object ProjectorDiscovery {
    private const val BROADCAST_ADDRESS = "255.255.255.255"
    private const val SEARCH_TIMEOUT_MS = 3000L
    private const val SOCKET_POLL_TIMEOUT_MS = 300

    suspend fun search(): List<DiscoveredProjector> = withContext(Dispatchers.IO) {
        val found = mutableListOf<DiscoveredProjector>()
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = SOCKET_POLL_TIMEOUT_MS

            val requestBytes = AwolCommands.SEARCH.code.toByteArray(Charsets.US_ASCII)
            socket.send(
                DatagramPacket(
                    requestBytes, requestBytes.size,
                    InetAddress.getByName(BROADCAST_ADDRESS), AwolCommands.PORT
                )
            )

            // A manual deadline, not withTimeoutOrNull: DatagramSocket.receive() is a
            // blocking call, not a suspend function, so cooperative coroutine
            // cancellation would never actually interrupt this loop.
            val deadline = System.currentTimeMillis() + SEARCH_TIMEOUT_MS
            val buffer = ByteArray(1024)
            while (System.currentTimeMillis() < deadline) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (e: SocketTimeoutException) {
                    continue
                }
                val ip = packet.address.hostAddress ?: continue
                if (found.none { it.ipAddress == ip }) {
                    found.add(DiscoveredProjector(ip, String(packet.data, 0, packet.length, Charsets.US_ASCII)))
                }
            }
        }
        found
    }
}
