package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// The Lens & Status card showed these replies verbatim ("1620 1590 0 0 0 0 0"). The response
// sheet says %3FANS and %3TEMP are per-sensor lists and %3SINF is six fields (video format,
// audio format, colour depth, colour format, HDR format, colour space), with 255 meaning "no
// information". It gives no code tables for the numeric fields, so nothing else is decoded.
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
    fun `values the projector adds later are shown, unnamed`() {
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

    @Test
    fun `unparseable values are left alone rather than guessed at`() {
        // Better to show something unexpected than to hide it behind a wrong label.
        assertEquals("weird", formatFanSpeeds("weird"))
        assertEquals("weird", formatTemperatures("weird"))
    }
}
