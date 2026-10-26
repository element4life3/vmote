package com.mkonieczki.valerionremote.net
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull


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
            assertEquals("b8:d8:2d:ad:2b:b6", WakeOnLan.normalizeMac(input), input)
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
            assertNull(WakeOnLan.normalizeMac(input), input)
        }
    }

    @Test
    fun `magic packet is six FF bytes then the MAC sixteen times`() {
        val packet = WakeOnLan.magicPacket("b8:d8:2d:ad:2b:b6")
        val mac = byteArrayOf(0xb8.toByte(), 0xd8.toByte(), 0x2d, 0xad.toByte(), 0x2b, 0xb6.toByte())

        assertEquals(102, packet.size)
        assertContentEquals(ByteArray(6) { 0xff.toByte() }, packet.copyOfRange(0, 6))
        for (i in 0 until 16) {
            assertContentEquals(mac, packet.copyOfRange(6 + i * 6, 12 + i * 6), "repeat $i")
        }
    }

}
