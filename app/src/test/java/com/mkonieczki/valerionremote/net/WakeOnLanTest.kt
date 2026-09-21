package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class WakeOnLanTest {

    @Test
    fun `accepts the common ways of writing a MAC address`() {
        // People copy these from settings screens, labels, and router pages in any of
        // these shapes; all must end up as one canonical form.
        listOf(
            "b8:d8:2d:ad:2b:b6",
            "B8:D8:2D:AD:2B:B6",
            "b8-d8-2d-ad-2b-b6",
            "b8d8.2dad.2bb6",
            "b8d82dad2bb6",
            "  b8:d8:2d:ad:2b:b6  ",
        ).forEach { input ->
            assertEquals(input, "b8:d8:2d:ad:2b:b6", WakeOnLan.normalizeMac(input))
        }
    }

    @Test
    fun `rejects input that isn't a usable MAC address`() {
        listOf(
            "",
            "b8:d8:2d:ad:2b",          // too short
            "b8:d8:2d:ad:2b:b6:00",    // too long
            "g8:d8:2d:ad:2b:b6",       // not hex
            "192.168.68.77",           // an IP address pasted into the wrong field
            "00:00:00:00:00:00",       // what Chromecast's info page shows in place of the MAC
            "ff:ff:ff:ff:ff:ff",       // broadcast, not a device
        ).forEach { input ->
            assertNull(input, WakeOnLan.normalizeMac(input))
        }
    }

    @Test
    fun `magic packet is six FF bytes then the MAC sixteen times`() {
        val packet = WakeOnLan.magicPacket("b8:d8:2d:ad:2b:b6")
        val mac = byteArrayOf(0xb8.toByte(), 0xd8.toByte(), 0x2d, 0xad.toByte(), 0x2b, 0xb6.toByte())

        assertEquals(102, packet.size)
        assertArrayEquals(ByteArray(6) { 0xff.toByte() }, packet.copyOfRange(0, 6))
        for (i in 0 until 16) {
            assertArrayEquals("repeat $i", mac, packet.copyOfRange(6 + i * 6, 12 + i * 6))
        }
    }

    @Test
    fun `send delivers the magic packet over UDP`() = runTest {
        DatagramSocket(0, InetAddress.getLoopbackAddress()).use { listener ->
            listener.soTimeout = 3000

            WakeOnLan.send("b8:d8:2d:ad:2b:b6", InetAddress.getLoopbackAddress(), listener.localPort)

            val received = DatagramPacket(ByteArray(256), 256)
            listener.receive(received)
            assertArrayEquals(
                WakeOnLan.magicPacket("b8:d8:2d:ad:2b:b6"),
                received.data.copyOfRange(0, received.length)
            )
        }
    }
}
