package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals


class StatusTextRowTest {

    @Test
    fun `the Format and Audio rows read the Signal reply`() {
        val values = mapOf("SINF" to "3840*2160p@24Hz 6 3 2 1 2")
        assertEquals("3840×2160 · 24 Hz", values.shown("SINF"))
        assertEquals("HDR10 · 12-bit · 4:4:4 · BT.2020", values.shown(FORMAT_ROW))
        assertEquals("DTS-HD", values.shown(AUDIO_ROW))
    }

    @Test
    fun `no Signal reply shows a dash`() {
        assertEquals("—", emptyMap<String, String>().shown(FORMAT_ROW))
        assertEquals("—", emptyMap<String, String>().shown(AUDIO_ROW))
    }

    @Test
    fun `nothing playing says No signal as the Signal row does`() {
        val idle = mapOf("SINF" to "0*0p@0Hz 0 255 3 0 0")
        assertEquals("No signal", idle.shown("SINF"))
        assertEquals("No signal", idle.shown(FORMAT_ROW))
        assertEquals("No signal", idle.shown(AUDIO_ROW))
    }

    @Test
    fun `motion reads as its setting's name`() {
        assertEquals("Off", mapOf("MOTN" to "0").shown("MOTN"))
        assertEquals("Film", mapOf("MOTN" to "2").shown("MOTN"))
        assertEquals("Smooth", mapOf("MOTN" to "5").shown("MOTN"))
        // A value outside the sheet's list is shown as it came.
        assertEquals("9", mapOf("MOTN" to "9").shown("MOTN"))
    }
}
