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
    fun `temperatures list the sensors that are reporting`() {
        assertEquals("30 °C, 47 °C", formatTemperatures("30 47 0 0 0 0 0"))
    }

    @Test
    fun `temperatures with nothing reporting have no value`() {
        assertNull(formatTemperatures("0 0 0 0 0 0 0"))
    }

    @Test
    fun `signal info shows the video format`() {
        assertEquals("3840*2160p@60Hz", formatSignalInfo("3840*2160p@60Hz 1 10 2 1 1"))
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
