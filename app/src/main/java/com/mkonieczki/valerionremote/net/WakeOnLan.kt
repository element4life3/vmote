package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

// In standby the Visionmaster drops off the network entirely (no ping, no search reply, no
// TCP), so the AWOL Link power command can't reach it. A Wake-on-LAN magic packet does: on
// the user's Visionmaster Max, one broadcast to UDP port 9 brought it fully on within ~2s.
//
// The MAC has to come from the user: Android 10+ hides the ARP table from apps, AWOL Link has
// no MAC query, and the projector's Cast info page masks it as 00:00:00:00:00:00.
object WakeOnLan {
    const val PORT = 9

    /** The MAC in canonical "aa:bb:cc:dd:ee:ff" form, or null if [input] isn't a usable MAC. */
    fun normalizeMac(input: String): String? {
        val hex = input.trim().replace(Regex("[:.\\-]"), "").lowercase()
        if (!hex.matches(Regex("[0-9a-f]{12}"))) return null
        if (hex == "000000000000" || hex == "ffffffffffff") return null
        return hex.chunked(2).joinToString(":")
    }

    /** Six 0xFF bytes followed by the MAC repeated sixteen times. [mac] must be normalized. */
    fun magicPacket(mac: String): ByteArray {
        val macBytes = mac.split(":").map { it.toInt(16).toByte() }.toByteArray()
        return ByteArray(6) { 0xff.toByte() } + ByteArray(16 * 6) { macBytes[it % 6] }
    }

    suspend fun send(
        mac: String,
        address: InetAddress = InetAddress.getByName("255.255.255.255"),
        port: Int = PORT
    ) = withContext(Dispatchers.IO) {
        val packet = magicPacket(mac)
        DatagramSocket().use { socket ->
            socket.broadcast = true
            socket.send(DatagramPacket(packet, packet.size, address, port))
        }
    }
}
