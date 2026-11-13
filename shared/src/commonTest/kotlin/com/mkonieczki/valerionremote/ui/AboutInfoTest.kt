package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.urlDecode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun `copy text is the firmware shown - or null when there is none`() {
        assertEquals("V0000.01.00E.Q0718", firmwareCopyText("V0000.01.00E.Q0718 23 OEM01.0.0.0"))
        assertNull(firmwareCopyText(null))
        assertNull(firmwareCopyText("ERR1"))
    }

    @Test
    fun `version is the name - marked dev on a debug build`() {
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
    fun `feedback body starts with room to write - then lists the details`() {
        val body = email().body
        assertTrue(body.startsWith("\n\n"))
        listOf(
            "VMote version: 1.5",
            "Device: samsung SM-F956B",
            "Android: 15",
            "Projector: VisionMaster Max",
            "Projector firmware: V0000.01.00E.Q0718",
        ).forEach { assertTrue(body.lines().contains(it), "missing $it in $body") }
    }

    @Test
    fun `feedback says unknown for a missing model or firmware`() {
        val body = email(model = null, firmware = null).body
        assertTrue(body.lines().contains("Projector: unknown"))
        assertTrue(body.lines().contains("Projector firmware: unknown"))
    }

    // --- Projector details (1.9): what helps support a model or region we don't have ---------

    private val lists = mapOf(
        PictureGroup.SDR to listOf("Vivid", "Standard", "Theater", "FILMMAKER MODE"),
        PictureGroup.DOLBY_VISION to listOf("Dolby Vision Bright", "Dolby Vision Dark"),
    )

    private fun detailed(readings: Map<String, String>?) =
        feedbackEmail("1.9", "samsung SM-F956B", "16", "VisionMaster Max", "V0000.01.00E.Q0718", readings, lists).body.lines()

    @Test
    fun `connected - the details give input - the raw signal codes and the picture mode`() {
        val body = detailed(mapOf("INPT" to "32", "SINF" to "3840*2160p@24Hz 4 2 0 1 2", "PICT" to "HDR Theater"))
        listOf(
            "Projector details (to help support other models):",
            "Input: HDMI 2",
            "Signal: 3840*2160p@24Hz 4 2 0 1 2",
            "Picture mode: HDR Theater",
        ).forEach { assertTrue(body.contains(it), "missing $it in $body") }
    }

    @Test
    fun `every format's learned picture modes are listed - unseen ones say so`() {
        val body = detailed(null)
        assertTrue(body.contains("SDR picture modes: Vivid, Standard, Theater, FILMMAKER MODE"))
        assertTrue(body.contains("HDR picture modes: (not seen yet)"))
        assertTrue(body.contains("HDR10+ picture modes: (not seen yet)"))
        assertTrue(body.contains("Dolby Vision picture modes: Dolby Vision Bright, Dolby Vision Dark"))
    }

    @Test
    fun `not connected - the live readings say so but the learned lists are still sent`() {
        val body = detailed(null)
        assertTrue(body.contains("Input: not connected"))
        assertTrue(body.contains("Signal: not connected"))
        assertTrue(body.contains("Picture mode: not connected"))
        assertTrue(body.contains("SDR picture modes: Vivid, Standard, Theater, FILMMAKER MODE"))
    }

    @Test
    fun `connected with a reading still missing says unknown`() {
        val body = detailed(mapOf("INPT" to "30"))
        assertTrue(body.contains("Input: Home"))
        assertTrue(body.contains("Signal: unknown"))
        assertTrue(body.contains("Picture mode: unknown"))
    }

    @Test
    fun `only the named readings go out - never the rest of what the projector reported`() {
        val body = detailed(mapOf("INPT" to "32", "SVER" to "secret-ish", "MAC" to "00:1A:2B:3C:4D:5E")).joinToString("\n")
        assertFalse(body.contains("00:1A:2B:3C:4D:5E"))
        assertFalse(body.contains("secret-ish"))
    }

    // Gmail ignores EXTRA_SUBJECT/EXTRA_TEXT on ACTION_SENDTO (tested on the Fold, 2026-10-16: subject and body
    // blank), but reads them from the mailto: URI itself (RFC 6068).
    @Test
    fun `the mailto link carries the subject and body - percent-encoded`() {
        val uri = feedbackMailto(FeedbackEmail("VMote feedback", "\n\nLine 1 & more\nModes: Vivid, Theater (100%)?#"))
        assertEquals(
            "mailto:vmote.remote@gmail.com?subject=VMote%20feedback&body=%0A%0ALine%201%20%26%20more%0AModes%3A%20Vivid%2C%20Theater%20%28100%25%29%3F%23",
            uri,
        )
    }

    @Test
    fun `the mailto link decodes back to the exact email`() {
        val email = detailedEmail()
        val uri = feedbackMailto(email)
        val query = uri.substringAfter('?').split('&').associate { it.substringBefore('=') to urlDecode(it.substringAfter('=').replace("+", "%2B")) }
        assertEquals(email.subject, query["subject"])
        assertEquals(email.body, query["body"])
        assertFalse(uri.contains('+'))
        assertFalse(uri.contains(' '))
    }

    private fun detailedEmail() =
        feedbackEmail("1.9", "samsung SM-F956B", "16", "VisionMaster Max", "V0000.01.00E.Q0718",
            mapOf("INPT" to "32", "SINF" to "3840*2160p@24Hz 4 2 0 1 2", "PICT" to "HDR Theater"), lists)
}
