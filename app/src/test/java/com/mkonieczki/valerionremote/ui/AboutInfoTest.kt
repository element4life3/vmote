package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutInfoTest {

    @Test
    fun `firmware is the first token of the SVER reply`() {
        assertEquals("V0000.01.00E.Q0718", firmwareText("V0000.01.00E.Q0718 23 OEM01.0.0.0"))
        assertEquals("V1.2", firmwareText("  V1.2  "))
    }

    @Test
    fun `no firmware reading shows the placeholder`() {
        assertEquals(NO_VALUE, firmwareText(null))
        assertEquals(NO_VALUE, firmwareText(""))
        assertEquals(NO_VALUE, firmwareText("   "))
        assertEquals(NO_VALUE, firmwareText("ERR1"))
        assertEquals(NO_VALUE, firmwareText("ERR4"))
    }

    @Test
    fun `a good reply replaces the remembered firmware`() {
        assertEquals("V2 23 OEM", firmwareToRemember("V1", "V2 23 OEM"))
        assertEquals("V1", firmwareToRemember(null, " V1 "))
    }

    @Test
    fun `an error or blank reply keeps the remembered firmware`() {
        assertEquals("V1", firmwareToRemember("V1", "ERR1"))
        assertEquals("V1", firmwareToRemember("V1", null))
        assertEquals("V1", firmwareToRemember("V1", "  "))
        assertNull(firmwareToRemember(null, "ERR4"))
    }

    @Test
    fun `copy text is the firmware shown, or null when there is none`() {
        assertEquals("V0000.01.00E.Q0718", firmwareCopyText("V0000.01.00E.Q0718 23 OEM01.0.0.0"))
        assertNull(firmwareCopyText(null))
        assertNull(firmwareCopyText("ERR1"))
    }

    @Test
    fun `version is the name, marked dev on a debug build`() {
        assertEquals("1.5", versionText("1.5", debug = false))
        assertEquals("1.5 (dev)", versionText("1.5", debug = true))
        assertEquals(NO_VALUE, versionText(null, debug = false))
        assertEquals(NO_VALUE, versionText(null, debug = true))
    }

    private fun email(model: String? = "VisionMaster Max", firmware: String? = "V0000.01.00E.Q0718") =
        feedbackEmail("1.5", "samsung SM-F956B", "15", model, firmware)

    @Test
    fun `feedback goes to the support address with a fixed subject`() {
        assertEquals("vmote.remote@gmail.com", FEEDBACK_ADDRESS)
        assertEquals("VMote feedback", email().subject)
    }

    @Test
    fun `feedback body starts with room to write, then lists the details`() {
        val body = email().body
        assertTrue(body.startsWith("\n\n"))
        listOf(
            "VMote version: 1.5",
            "Phone: samsung SM-F956B",
            "Android: 15",
            "Projector: VisionMaster Max",
            "Projector firmware: V0000.01.00E.Q0718",
        ).forEach { assertTrue("missing $it in $body", body.lines().contains(it)) }
    }

    @Test
    fun `feedback says unknown for a missing model or firmware`() {
        val body = email(model = null, firmware = null).body
        assertTrue(body.lines().contains("Projector: unknown"))
        assertTrue(body.lines().contains("Projector firmware: unknown"))
    }
}
