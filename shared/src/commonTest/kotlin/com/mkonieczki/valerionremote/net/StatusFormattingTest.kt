package com.mkonieczki.valerionremote.net
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull


// The Lens & Status card showed these replies verbatim ("1620 1590 0 0 0 0 0"). The response
// sheet says %3FANS and %3TEMP are per-sensor lists and %3SINF is six fields (video format,
// audio format, colour depth, colour format, HDR format, colour primaries), with 255 meaning "no
// information". AWOL sent the %3SINF code tables on 2026-10-16 (docs/protocol/awol-link-sinf-codes.csv).
class StatusFormattingTest {

    @Test
    fun `fan speeds list the sensors that are reporting`() {
        // Captured from the user's Visionmaster Max: two fans, the rest unused.
        assertEquals("1620, 1590 rpm", formatFanSpeeds("1620 1590 0 0 0 0 0"))
        assertEquals("1620 rpm", formatFanSpeeds("1620"))
    }

    @Test
    fun `fan speeds with nothing reporting have no value`() {
        assertNull(formatFanSpeeds("0 0 0 0 0 0 0"))
        assertNull(formatFanSpeeds(""))
    }

    @Test
    fun `temperatures name the ambient and laser readings`() {
        // AWOL support (2026-09-29): first value ambient, second laser, the rest unassigned (0).
        assertEquals("Ambient 30 °C · Laser 47 °C", formatTemperatures("30 47 0 0 0 0 0"))
    }

    @Test
    fun `a reading that isn't reporting is left out`() {
        assertEquals("Laser 47 °C", formatTemperatures("0 47 0 0 0 0 0"))
        assertEquals("Ambient 30 °C", formatTemperatures("30 0 0 0 0 0 0"))
    }

    @Test
    fun `values the projector adds later are shown - unnamed`() {
        assertEquals("Ambient 30 °C · Laser 47 °C · 52 °C", formatTemperatures("30 47 52 0 0 0 0"))
    }

    @Test
    fun `temperatures with nothing reporting have no value`() {
        assertNull(formatTemperatures("0 0 0 0 0 0 0"))
    }

    @Test
    fun `signal info shows resolution and refresh rate`() {
        assertEquals("3840×2160 · 60 Hz", formatSignalInfo("3840*2160p@60Hz 1 10 2 1 1"))
        // Captured 2026-09-23 while Dolby Vision + Atmos played from a built-in app.
        assertEquals("3840×2160 · 25 Hz", formatSignalInfo("3840*2160p@25Hz 3 2 0 4 0"))
    }

    @Test
    fun `interlaced signals keep their i`() {
        assertEquals("1920×1080i · 50 Hz", formatSignalInfo("1920*1080i@50Hz 1 8 0 0 0"))
    }

    @Test
    fun `fractional refresh rates are kept`() {
        assertEquals("1920×1080 · 23.976 Hz", formatSignalInfo("1920*1080p@23.976Hz"))
    }

    @Test
    fun `an unexpected video format is shown as sent`() {
        assertEquals("weird", formatSignalInfo("weird 1 2 3 4 5"))
    }

    @Test
    fun `signal info reports no signal when the projector has none`() {
        // What the projector sends while sitting on its Home screen.
        assertEquals("No signal", formatSignalInfo("0*0p@0Hz 0 255 3 0 0"))
        // The sheet's "no information" reply.
        assertEquals("No signal", formatSignalInfo("255"))
        assertEquals("No signal", formatSignalInfo(""))
    }

    // A Visionmaster Pro2 (firmware V02.01.00E.Q0718) on its Home screen leaves out the "*" and
    // one 0 (reported by Hattan, the Home Assistant integration's author, 2026-10-30).
    @Test
    fun `the Pro2's Home screen reply is no signal too`() {
        val pro2Idle = "00p@0Hz 0 255 3 0 0"
        assertEquals("No signal", formatSignalInfo(pro2Idle))
        assertNull(formatSignalFormat(pro2Idle))
        assertNull(signalSummary(pro2Idle))
    }

    @Test
    fun `a real picture with a zero in its rate is still a picture`() {
        assertEquals("3840×2160 · 60 Hz", formatSignalInfo("3840*2160p@60Hz 0 1 3 4 2"))
    }

    @Test
    fun `unparseable values are left alone rather than guessed at`() {
        // Better to show something unexpected than to hide it behind a wrong label.
        assertEquals("weird", formatFanSpeeds("weird"))
        assertEquals("weird", formatTemperatures("weird"))
    }

    // Readings measured on the user's Visionmaster Max, 2026-09-29 (see the %3SINF test session notes).

    @Test
    fun `format names HDR - depth and colour format`() {
        assertEquals("HDR10 · 12-bit · 4:4:4 · BT.2020", formatSignalFormat("3840*2160p@24Hz 6 3 2 1 2"))  // UHD Blu-ray, Deep Colour auto
        assertEquals("HDR10 · 10-bit · 4:2:0 · BT.2020", formatSignalFormat("3840*2160p@60Hz 0 2 0 1 2"))  // YouTube HDR
        assertEquals("SDR · 8-bit · 4:2:0 · BT.709", formatSignalFormat("1428*1080p@24Hz 0 1 0 0 0"))     // YouTube SDR
        assertEquals("HLG · 10-bit · 4:2:0 · BT.2020", formatSignalFormat("3840*2160p@30Hz 0 2 0 2 2"))
        assertEquals("HDR10+ · 10-bit · 4:2:0 · BT.2020", formatSignalFormat("3840*2160p@24Hz 3 2 0 3 2"))
        assertEquals("HDR10 · 12-bit · RGB · BT.2020", formatSignalFormat("3840*2160p@24Hz 6 3 3 1 2"))
    }

    @Test
    fun `format names DCI-P3 primaries and the rarest depths from AWOL's table`() {
        assertEquals("HDR10 · 10-bit · 4:2:0 · DCI-P3", formatSignalFormat("3840*2160p@24Hz 0 2 0 1 1"))
        assertEquals("SDR · 6-bit · RGB · BT.709", formatSignalFormat("1920*1080p@60Hz 0 0 3 0 0"))
        assertEquals("SDR · 16-bit · 4:4:4 · BT.709", formatSignalFormat("1920*1080p@60Hz 0 4 2 0 0"))
    }

    @Test
    fun `Dolby Vision is named on its own`() {
        // Its depth and format describe the 8-bit RGB carrier over HDMI, not the picture.
        assertEquals("Dolby Vision", formatSignalFormat("3840*2160p@24Hz 3 1 3 4 0"))
        assertEquals("Dolby Vision", formatSignalFormat("3840*2160p@30Hz 3 2 0 4 0"))
    }

    @Test
    fun `4 2 2 hides the depth - which always reads 8-bit`() {
        assertEquals("HDR10 · 4:2:2 · BT.2020", formatSignalFormat("3840*2160p@24Hz 6 1 1 1 2"))
    }

    @Test
    fun `nothing playing has no format`() {
        assertNull(formatSignalFormat("0*0p@0Hz 0 255 3 0 0"))
        assertNull(formatSignalFormat(""))
    }

    @Test
    fun `unknown codes are left out rather than guessed`() {
        assertEquals("HDR10 · 4:4:4 · BT.2020", formatSignalFormat("3840*2160p@24Hz 6 9 2 1 2"))  // depth 9 unknown
        assertEquals("10-bit · 4:2:0 · BT.2020", formatSignalFormat("3840*2160p@24Hz 6 2 0 7 2"))  // HDR 7 unknown
        assertEquals("HDR10 · 10-bit · 4:2:0", formatSignalFormat("3840*2160p@24Hz 6 2 0 1 255"))  // primaries unavailable
        assertEquals("HDR10 · 10-bit · 4:2:0", formatSignalFormat("3840*2160p@24Hz 6 2 0 1 7"))    // primaries 7 unknown
        assertNull(formatSignalFormat("3840*2160p@24Hz"))                                  // fields missing
        assertNull(formatSignalFormat("weird"))
    }

    @Test
    fun `audio names every format in AWOL's table`() {
        val expected = listOf(
            "PCM", "AAC", "HE-AAC", "Dolby Audio", "Dolby Atmos", "DTS", "DTS-HD", "DTS:X",
            "MP3", "FLAC", "WMA", "MPEG", "Other", "Multiple tracks",
        )
        expected.forEachIndexed { code, name ->
            assertEquals(name, formatSignalAudio("3840*2160p@24Hz $code 2 0 1 2"))
        }
    }

    @Test
    fun `audio from real signals`() {
        assertEquals("DTS-HD", formatSignalAudio("3840*2160p@24Hz 6 3 2 1 2"))       // UHD Blu-ray
        assertEquals("Dolby Audio", formatSignalAudio("3840*2160p@25Hz 3 2 0 4 0"))  // AWOL's example, a Dolby Vision stream
    }

    @Test
    fun `no audio value with nothing playing - when unavailable - or for an unknown code`() {
        assertNull(formatSignalAudio("0*0p@0Hz 0 255 3 0 0"))
        assertNull(formatSignalAudio("3840*2160p@24Hz 255 2 0 1 2"))
        assertNull(formatSignalAudio("3840*2160p@24Hz 14 2 0 1 2"))
        assertNull(formatSignalAudio("3840*2160p@24Hz"))
        assertNull(formatSignalAudio(""))
    }

    @Test
    fun `resolutions get their everyday names`() {
        assertEquals("4K", resolutionName(3840, 2160, interlaced = false))
        assertEquals("4K", resolutionName(4096, 2160, interlaced = false))
        assertEquals("1080p", resolutionName(1920, 1080, interlaced = false))
        assertEquals("1080i", resolutionName(1920, 1080, interlaced = true))
        assertEquals("720p", resolutionName(1280, 720, interlaced = false))
        assertEquals("1440p", resolutionName(2560, 1440, interlaced = false))
        assertEquals("576i", resolutionName(720, 576, interlaced = true))
        assertEquals("480p", resolutionName(720, 480, interlaced = false))
        // Anything else is shown as it is.
        assertEquals("1366×768", resolutionName(1366, 768, interlaced = false))
    }

    @Test
    fun `signal summary for an HDR10 movie`() {
        val summary = signalSummary("3840*2160p@24Hz 4 2 0 1 2")!!
        assertEquals("4K HDR10", summary.headline)
        assertEquals("24 Hz", summary.refreshRate)
        assertEquals("Dolby Atmos", summary.audio)
        assertEquals(listOf("10-bit", "BT.2020"), summary.details)
    }

    @Test
    fun `signal summary for everyday SDR`() {
        val summary = signalSummary("1920*1080p@60Hz 0 1 0 0 0")!!
        assertEquals("1080p SDR", summary.headline)
        assertEquals("60 Hz", summary.refreshRate)
        assertEquals("PCM", summary.audio)
        assertEquals(listOf("8-bit", "BT.709"), summary.details)
    }

    @Test
    fun `signal summary follows the Format row's rules`() {
        // Dolby Vision: depth and primaries describe the carrier, so neither is shown.
        assertEquals(emptyList<String>(), signalSummary("3840*2160p@24Hz 3 1 3 4 0")!!.details)
        assertEquals("4K Dolby Vision", signalSummary("3840*2160p@24Hz 3 1 3 4 0")!!.headline)
        // 4:2:2 always reports 8-bit, so the depth is left out.
        assertEquals(listOf("BT.2020"), signalSummary("3840*2160p@24Hz 0 1 1 1 2")!!.details)
        // Unknown or unavailable codes are left out, not guessed.
        val unknown = signalSummary("3840*2160p@23.976Hz 255 9 0 7 255")!!
        assertEquals("4K", unknown.headline)
        assertEquals("23.976 Hz", unknown.refreshRate)
        assertNull(unknown.audio)
        assertEquals(emptyList<String>(), unknown.details)
    }

    @Test
    fun `no signal summary when nothing is playing or the reply is odd`() {
        assertNull(signalSummary("0*0p@0Hz 0 255 3 0 0"))
        assertNull(signalSummary("255 255 255 255 255 255"))
        assertNull(signalSummary("3840*2160p@24Hz"))
        assertNull(signalSummary("weird 0 1 0 0 0"))
        assertNull(signalSummary(""))
    }
}
