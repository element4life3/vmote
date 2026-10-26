package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

// Android's half of WakeOnLan (shared/.../WakeOnLan.kt): sending the magic packet.
suspend fun WakeOnLan.send(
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
