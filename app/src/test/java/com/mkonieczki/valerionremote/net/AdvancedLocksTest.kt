package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Measured on the user's Visionmaster Max (2026-10-03) by re-sending each setting's current value
// during each format: OK = changeable, ERR3 = locked. The %3SINF replies below are the real ones.
class AdvancedLocksTest {

    private val sdr = "1428*1080p@24Hz 0 1 0 0 0"
    private val hdr10 = "3840*2160p@60Hz 3 2 0 1 2"
    private val hlg = "1920*1080p@30Hz 0 2 0 2 2"
    private val hdr10Plus = "3840*2160p@24Hz 3 2 0 3 2"
    private val dolbyVision = "3840*2160p@25Hz 3 2 0 4 0"

    @Test
    fun `gamma presets only work in SDR`() {
        assertNull(lockReason(LockableSetting.Gamma, sdr))
        assertEquals("Gamma is set by HDR10", lockReason(LockableSetting.Gamma, hdr10))
        assertEquals("Gamma is set by HLG", lockReason(LockableSetting.Gamma, hlg))
        assertEquals("Gamma is set by HDR10+", lockReason(LockableSetting.Gamma, hdr10Plus))
        assertEquals("Gamma is set by Dolby Vision", lockReason(LockableSetting.Gamma, dolbyVision))
    }

    @Test
    fun `tone mapping only works in HDR10`() {
        assertEquals("Tone mapping only works with HDR10", lockReason(LockableSetting.ToneMapping, sdr))
        assertNull(lockReason(LockableSetting.ToneMapping, hdr10))
        assertEquals("Tone mapping is set by HLG", lockReason(LockableSetting.ToneMapping, hlg))
        assertEquals("Tone mapping is set by HDR10+", lockReason(LockableSetting.ToneMapping, hdr10Plus))
        assertEquals("Tone mapping is set by Dolby Vision", lockReason(LockableSetting.ToneMapping, dolbyVision))
    }

    @Test
    fun `nothing is locked while the format is unknown`() {
        LockableSetting.entries.forEach { setting ->
            assertNull(lockReason(setting, null))
            assertNull(lockReason(setting, ""))
            assertNull(lockReason(setting, "garbage"))
            // An HDR code nobody has measured yet.
            assertNull(lockReason(setting, "3840*2160p@24Hz 3 2 0 9 2"))
        }
    }

    @Test
    fun `with no signal only tone mapping is locked`() {
        // Captured with nothing playing (the Home screen without a preview): there's no HDR10 to
        // map, and the projector refused tone mapping there (user, 2026-10-08). Gamma was never
        // seen refused with no signal, so it stays open.
        val noSignal = "0*0p@0Hz 0 255 3 0 0"
        assertEquals("Tone mapping only works with HDR10", lockReason(LockableSetting.ToneMapping, noSignal))
        assertNull(lockReason(LockableSetting.Gamma, noSignal))
    }

    @Test
    fun `each lockable setting is the command its row sends`() {
        assertEquals("GAMA", LockableSetting.Gamma.commandName)
        assertEquals("DYTM", LockableSetting.ToneMapping.commandName)
    }
}
