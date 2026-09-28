package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class DiscoveredProjector(val ipAddress: String, val rawResponse: String) {
    // The search reply is "%2ACKN=<device name>"; the whole value is the name (the user's
    // Visionmaster Max reports "VisionMaster Max x Valerion Visionmaster"). Null when the
    // reply carries no usable name, so callers can fall back to a generic label.
    val name: String?
        get() = (AwolResponseParser.parse(rawResponse) as? AwolResponse.Success)
            ?.takeIf { it.command == "ACKN" }
            ?.value
            ?.trim()
            ?.ifBlank { null }
}

object ProjectorDiscovery {
    private const val BROADCAST_ADDRESS = "255.255.255.255"
    private const val SEARCH_TIMEOUT_MS = 3000L
    private const val PROBE_INTERVAL_MS = 1000L
    private const val SOCKET_POLL_TIMEOUT_MS = 300

    /** Everyone who answers within the search window, or fewer if [stopWhen] ends it early. */
    suspend fun search(
        stopWhen: (List<DiscoveredProjector>) -> Boolean = { false },
    ): List<DiscoveredProjector> = withContext(Dispatchers.IO) {
        val found = mutableListOf<DiscoveredProjector>()
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.soTimeout = SOCKET_POLL_TIMEOUT_MS

            val requestBytes = AwolCommands.SEARCH.code.toByteArray(Charsets.US_ASCII)
            val probe = DatagramPacket(
                requestBytes, requestBytes.size,
                InetAddress.getByName(BROADCAST_ADDRESS), AwolCommands.PORT
            )

            // A manual deadline, not withTimeoutOrNull: DatagramSocket.receive() is a
            // blocking call, not a suspend function, so cooperative coroutine
            // cancellation would never actually interrupt this loop. isActive is checked
            // every poll so backing out of the search screen stops it within one interval.
            val deadline = System.currentTimeMillis() + SEARCH_TIMEOUT_MS
            var nextProbeAt = 0L
            val buffer = ByteArray(1024)

            while (isActive && System.currentTimeMillis() < deadline) {
                // Re-probe across the window: UDP broadcast is lossy, and a single dropped
                // packet would otherwise report "no projectors found" on a healthy network.
                val now = System.currentTimeMillis()
                if (now >= nextProbeAt) {
                    try {
                        socket.send(probe)
                    } catch (e: IOException) {
                        break
                    }
                    nextProbeAt = now + PROBE_INTERVAL_MS
                }

                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (e: SocketTimeoutException) {
                    continue
                } catch (e: IOException) {
                    // Return whatever was already found instead of throwing out of
                    // search() — the caller treats this as a plain list, not a throwing call.
                    break
                }
                val ip = packet.address.hostAddress ?: continue
                if (found.none { it.ipAddress == ip }) {
                    found.add(DiscoveredProjector(ip, String(packet.data, 0, packet.length, Charsets.US_ASCII)))
                    if (stopWhen(found)) break
                }
            }
        }
        found
    }
}
