package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscoveredProjectorTest {

    private fun nameFrom(raw: String) = DiscoveredProjector("192.168.68.77", raw).name

    @Test
    fun `name is the ACKN value the projector reported`() {
        // Captured verbatim from the user's Visionmaster Max on 2026-09-18.
        assertEquals(
            "VisionMaster Max x Valerion Visionmaster",
            nameFrom("%2ACKN=VisionMaster Max x Valerion Visionmaster")
        )
    }

    @Test
    fun `name ignores a trailing carriage return`() {
        assertEquals("VisionMaster Max", nameFrom("%2ACKN=VisionMaster Max\r"))
    }

    @Test
    fun `an empty ACKN value has no name`() {
        assertNull(nameFrom("%2ACKN="))
    }

    @Test
    fun `an error reply has no name`() {
        assertNull(nameFrom("%2ACKN=ERR3"))
    }

    @Test
    fun `a reply to some other command has no name`() {
        assertNull(nameFrom("%1POWR=1"))
    }

    @Test
    fun `an unparseable reply has no name`() {
        assertNull(nameFrom("hello"))
    }
}
