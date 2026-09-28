package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val DEVICE = "b8:d8:2d:ad:2b:b6"
private const val BLUETOOTH = "b8:d8:2d:ad:2b:b7"

// A line at row [row] (40 px apart, 30 px tall), starting at [left].
private fun line(text: String, row: Int, left: Int = 100, width: Int = 320) =
    ScannedLine(text, left = left, top = row * 40, right = left + width, bottom = row * 40 + 30)

// The user's Visionmaster Max Status page: each label above its value.
private fun statusPage(mac: String = DEVICE, bt: String = BLUETOOTH) = listOf(
    line("IP address", 0), line("192.168.68.79", 1),
    line("Device MAC address", 2), line(mac, 3),
    line("Bluetooth address", 4), line(bt, 5),
)

class MacScanReadingTest {

    @Test
    fun `the value under Device MAC address is found, not the Bluetooth one`() {
        assertEquals(MacReading.Found(DEVICE), readMac(statusPage()))
    }

    @Test
    fun `a Bluetooth address on its own is never offered`() {
        val lines = listOf(line("Bluetooth address", 0), line(BLUETOOTH, 1))
        assertEquals(MacReading.Nothing, readMac(lines))
    }

    @Test
    fun `BT as a label counts as Bluetooth`() {
        val lines = listOf(line("BT address", 0), line(BLUETOOTH, 1), line("Device MAC address", 2), line(DEVICE, 3))
        assertEquals(MacReading.Found(DEVICE), readMac(lines))
    }

    @Test
    fun `a label on the same line works, in any case`() {
        assertEquals(MacReading.Found(DEVICE), readMac(listOf(line("Device MAC address: B8:D8:2D:AD:2B:B6", 0))))
    }

    @Test
    fun `a label to the left on the same row works`() {
        val lines = listOf(
            line("Device MAC address", 0, left = 20, width = 200), line(DEVICE, 0, left = 260, width = 220),
            line("Bluetooth address", 1, left = 20, width = 200), line(BLUETOOTH, 1, left = 260, width = 220),
        )
        assertEquals(MacReading.Found(DEVICE), readMac(lines))
    }

    @Test
    fun `labels not in the picture - the user picks`() {
        assertEquals(MacReading.Choose(listOf(DEVICE, BLUETOOTH)), readMac(listOf(line(BLUETOOTH, 0), line(DEVICE, 1))))
    }

    @Test
    fun `one address with no label - keep scanning`() {
        // It might be the Bluetooth one: never filled in without its label.
        assertEquals(MacReading.Unlabelled, readMac(listOf(line(DEVICE, 0))))
    }

    @Test
    fun `an unlabelled number next to the labelled MAC doesn't stop it being found`() {
        // e.g. a 12-digit serial number elsewhere on the page.
        val lines = statusPage() + line("Serial number", 7) + line("123456789012", 8)
        assertEquals(MacReading.Found(DEVICE), readMac(lines))
    }

    @Test
    fun `two MAC-labelled addresses - the user picks`() {
        val lines = listOf(line("Wi-Fi MAC address", 0), line(DEVICE, 1), line("Ethernet MAC address", 2), line("b8:d8:2d:ad:2b:b8", 3))
        assertEquals(MacReading.Choose(listOf(DEVICE, "b8:d8:2d:ad:2b:b8")), readMac(lines))
    }

    @Test
    fun `OCR look-alikes are corrected inside an address`() {
        // O→0, l→1, S→5, Z→2, I→1, |→1
        val lines = listOf(line("Device MAC address", 0), line("OO:lA:2B:3C:4D:SE", 1))
        assertEquals(MacReading.Found("00:1a:2b:3c:4d:5e"), readMac(lines))
        val more = listOf(line("Device MAC address", 0), line("Z0:I|:ab:cd:ef:01", 1))
        assertEquals(MacReading.Found("20:11:ab:cd:ef:01"), readMac(more))
    }

    @Test
    fun `B and b are hex, never turned into 8`() {
        val lines = listOf(line("Device MAC address", 0), line("B8:BB:2d:ad:2b:b6", 1))
        assertEquals(MacReading.Found("b8:bb:2d:ad:2b:b6"), readMac(lines))
    }

    @Test
    fun `dots, dashes, spaces or no separators all read`() {
        for (text in listOf("b8.d8.2d.ad.2b.b6", "b8-d8-2d-ad-2b-b6", "b8 d8 2d ad 2b b6", "b8d82dad2bb6")) {
            assertEquals(text, MacReading.Found(DEVICE), readMac(listOf(line("Device MAC address", 0), line(text, 1))))
        }
    }

    @Test
    fun `all zeros and all Fs are not addresses`() {
        assertEquals(MacReading.Nothing, readMac(listOf(line("Device MAC address", 0), line("00:00:00:00:00:00", 1))))
        assertEquals(MacReading.Nothing, readMac(listOf(line("Device MAC address", 0), line("ff:ff:ff:ff:ff:ff", 1))))
    }

    @Test
    fun `an IP address is not an address`() {
        assertEquals(MacReading.Nothing, readMac(listOf(line("IP address", 0), line("192.168.68.79", 1))))
    }

    @Test
    fun `ordinary words are not addresses`() {
        assertEquals(MacReading.Nothing, readMac(listOf(line("All Settings System About Status", 0))))
    }

    @Test
    fun `the same address read twice counts once`() {
        val lines = statusPage() + line("Device MAC address", 7) + line(DEVICE, 8)
        assertEquals(MacReading.Found(DEVICE), readMac(lines))
    }

    @Test
    fun `nothing in view`() {
        assertEquals(MacReading.Nothing, readMac(emptyList()))
    }
}

class MacScanStabilizerTest {

    @Test
    fun `a found address is accepted on the second frame in a row`() {
        val s = MacScanStabilizer()
        assertNull(s.accept(MacReading.Found(DEVICE)))
        assertEquals(MacReading.Found(DEVICE), s.accept(MacReading.Found(DEVICE)))
    }

    @Test
    fun `a different read in between starts over`() {
        val s = MacScanStabilizer()
        assertNull(s.accept(MacReading.Found(DEVICE)))
        assertNull(s.accept(MacReading.Found("b8:d8:2d:ad:2b:86")))
        assertNull(s.accept(MacReading.Nothing))
        assertNull(s.accept(MacReading.Found(DEVICE)))
        assertEquals(MacReading.Found(DEVICE), s.accept(MacReading.Found(DEVICE)))
    }

    @Test
    fun `a choice is accepted when the same set is seen twice`() {
        val s = MacScanStabilizer()
        val choose = MacReading.Choose(listOf(DEVICE, BLUETOOTH))
        assertNull(s.accept(choose))
        assertEquals(choose, s.accept(MacReading.Choose(listOf(DEVICE, BLUETOOTH))))
    }

    @Test
    fun `unlabelled and nothing are never accepted`() {
        val s = MacScanStabilizer()
        repeat(3) { assertNull(s.accept(MacReading.Unlabelled)) }
        repeat(3) { assertNull(s.accept(MacReading.Nothing)) }
    }
}
