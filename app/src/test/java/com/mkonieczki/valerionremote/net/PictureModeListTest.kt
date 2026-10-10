package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Lists measured on the user's VisionMaster Max (firmware Q0718), 2026-10-09/10, and the Plus
// names from tester Joe's menu (2026-10-09).
class PictureModeListTest {
    private val sdrApp = "Vivid,Standard,Sports,Energy Saving,Theater,FILMMAKER MODE"
    private val sdrHdmi = "Vivid,Standard,Sports,Energy Saving,PC/Game,Theater,FILMMAKER MODE"
    private val hdrHdmi = "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Theater,FILMMAKER MODE,IMAX Mode"
    private val hdrApp = "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Theater,FILMMAKER MODE,IMAX Mode"
    private val dvApp = "Dolby Vision Bright,Dolby Vision Dark,Dolby Vision Custom"
    private val hdr10pApp = "HDR10+ Vivid,HDR10+ Standard,HDR10+ Theater"
    private val plusHdr = "HDR Dynamic,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Cinema,FILMMAKER MODE,IMAX Mode"

    @Test
    fun `a list is split, trimmed and blanks dropped`() {
        assertEquals(listOf("Vivid", "Energy Saving", "Theater"), parsePictureList(" Vivid, Energy Saving ,,Theater,"))
        assertNull(parsePictureList(null))
        assertNull(parsePictureList("  "))
        assertNull(parsePictureList(","))
    }

    @Test
    fun `the format comes from the whole list`() {
        assertEquals(PictureGroup.SDR, pictureListGroup(parsePictureList(sdrApp)!!))
        // FILMMAKER MODE alone would read as SDR; in an HDR list it's HDR's.
        assertEquals(PictureGroup.HDR, pictureListGroup(parsePictureList(hdrHdmi)!!))
        assertEquals(PictureGroup.HDR, pictureListGroup(listOf("FILMMAKER MODE", "IMAX Mode")))
        assertEquals(PictureGroup.DOLBY_VISION, pictureListGroup(parsePictureList(dvApp)!!))
        // "HDR10+ " before "HDR ": an HDR10+ list must not read as HDR.
        assertEquals(PictureGroup.HDR10_PLUS, pictureListGroup(parsePictureList(hdr10pApp)!!))
    }

    @Test
    fun `labels drop the format and shorten Filmmaker`() {
        assertEquals("Cinema", pictureModeLabel("HDR Cinema"))
        assertEquals("Dark", pictureModeLabel("Dolby Vision Dark"))
        assertEquals("Theater", pictureModeLabel("HDR10+ Theater"))
        assertEquals("Filmmaker", pictureModeLabel("FILMMAKER MODE"))
        assertEquals("IMAX Mode", pictureModeLabel("IMAX Mode"))
        assertEquals("Dynamic", pictureModeLabel("Dynamic"))
    }

    @Test
    fun `an unknown name is shown and sent as is`() {
        val command = pictureModeCommand("Night Owl")
        assertEquals("%3PICT Night Owl", command.code)
        assertEquals("Night Owl", command.label)
    }

    @Test
    fun `a key sends exactly the listed name`() {
        assertEquals("%3PICT HDR Cinema", pictureModeCommand("HDR Cinema").code)
        assertEquals("Cinema", pictureModeCommand("HDR Cinema").label)
    }

    @Test
    fun `the source says HDMI n, built-in app, or Home screen`() {
        assertEquals("HDMI 2", pictureSourceLabel("32", "1920*1080p@60Hz 3 3 2 0 0"))
        assertEquals("Built-in app", pictureSourceLabel("30", "3840*2160p@24Hz 3 2 0 3 2"))
        assertEquals("Home screen", pictureSourceLabel("30", "0*0p@0Hz 0 255 3 0 0"))
        assertNull(pictureSourceLabel(null, null))
    }

    @Test
    fun `with a list, the panel is the projector's modes in its order, none locked`() {
        val panel = picturePanelOf(mapOf("PICL" to hdrHdmi, "PICT" to "HDR Theater", "INPT" to "32"))!!
        assertEquals(PictureGroup.HDR, panel.group)
        assertTrue(panel.fromProjector)
        assertEquals("HDMI 2", panel.source)
        assertEquals(
            listOf("Vivid", "Standard", "Sports", "Energy Saving", "Game", "Theater", "Filmmaker", "IMAX Mode"),
            panel.keys.map { it.command.label },
        )
        assertTrue(panel.keys.all { it.lock == null })
    }

    @Test
    fun `a Plus's names are used and light up`() {
        val readings = mapOf("PICL" to plusHdr, "PICT" to "HDR Cinema", "INPT" to "31")
        val panel = picturePanelOf(readings)!!
        val lit = panel.keys.filter { isActive(it.command, readings) }.map { it.command.label }
        assertEquals(listOf("Cinema"), lit)
        assertEquals("%3PICT HDR Dynamic", panel.keys.first().command.code)
    }

    @Test
    fun `Filmmaker in HDR lights in the HDR panel`() {
        val readings = mapOf("PICL" to hdrApp, "PICT" to "FILMMAKER MODE", "INPT" to "30")
        val panel = picturePanelOf(readings)!!
        assertEquals(PictureGroup.HDR, panel.group)
        assertEquals(listOf("Filmmaker"), panel.keys.filter { isActive(it.command, readings) }.map { it.command.label })
    }

    @Test
    fun `a list and a mode from different formats light nothing`() {
        // Content just changed: the list is still SDR's, the mode already HDR's. The next poll settles it.
        val readings = mapOf("PICL" to sdrApp, "PICT" to "HDR Theater")
        assertTrue(picturePanelOf(readings)!!.keys.none { isActive(it.command, readings) })
    }

    @Test
    fun `without a list, the panel falls back to AWOL's modes with locks`() {
        val readings = mapOf("PICT" to "Vivid", "INPT" to "30", "SINF" to "1920*1080p@60Hz 3 3 2 0 0")
        val panel = picturePanelOf(readings)!!
        assertFalse(panel.fromProjector)
        assertEquals(PictureGroup.SDR, panel.group)
        assertEquals(AwolCommands.PICTURE_MODES_SDR, panel.keys.map { it.command })
        // Game modes off HDMI stay locked in the fallback, as in 1.7 before PICL.
        assertEquals("Game modes only work with an HDMI source", panel.keys.first { it.command.label == "PC/Game" }.lock)
    }

    @Test
    fun `the Italian Max still works without a list`() {
        // Reports "Cinema" in SDR and "HDR Theater" in HDR (tester, fixed in 1.4).
        val sdr = mapOf("PICT" to "Cinema")
        val sdrPanel = picturePanelOf(sdr)!!
        assertEquals(PictureGroup.SDR, sdrPanel.group)
        assertEquals(listOf("Theater"), sdrPanel.keys.filter { isActive(it.command, sdr) }.map { it.command.label })
        val hdr = mapOf("PICT" to "HDR Theater")
        assertEquals(listOf("Theater"), picturePanelOf(hdr)!!.keys.filter { isActive(it.command, hdr) }.map { it.command.label })
    }

    @Test
    fun `the Italian Max with a list sends its own names`() {
        val sdr = mapOf("PICL" to "Vivid,Standard,Sports,Energy Saving,Cinema,FILMMAKER MODE", "PICT" to "Cinema")
        val key = picturePanelOf(sdr)!!.keys.first { it.command.label == "Cinema" }
        assertEquals("%3PICT Cinema", key.command.code)
        assertTrue(isActive(key.command, sdr))
        val hdr = mapOf("PICL" to hdrApp, "PICT" to "HDR Theater")
        assertEquals("%3PICT HDR Theater", picturePanelOf(hdr)!!.keys.first { it.command.label == "Theater" }.command.code)
    }

    @Test
    fun `nothing to go on means no panel`() {
        assertNull(picturePanelOf(emptyMap()))
    }

    @Test
    fun `game sightings survive a round trip and junk is dropped`() {
        val sightings = mapOf(PictureGroup.SDR to true, PictureGroup.DOLBY_VISION to false)
        assertEquals(sightings, decodeGameSightings(encodeGameSightings(sightings)))
        assertEquals(emptyMap<PictureGroup, Boolean>(), decodeGameSightings(null))
        assertEquals(emptyMap<PictureGroup, Boolean>(), decodeGameSightings(""))
        assertEquals(mapOf(PictureGroup.HDR to true), decodeGameSightings("HDR=1,NOPE=1,SDR=x"))
    }

    @Test
    fun `a sighting is only recorded on HDMI with a list`() {
        val none = emptyMap<PictureGroup, Boolean>()
        assertEquals(mapOf(PictureGroup.SDR to true), recordGameSighting(none, mapOf("PICL" to sdrHdmi, "INPT" to "32")))
        assertEquals(mapOf(PictureGroup.DOLBY_VISION to false), recordGameSighting(none, mapOf("PICL" to dvApp, "INPT" to "31")))
        assertEquals(none, recordGameSighting(none, mapOf("PICL" to sdrApp, "INPT" to "30")))
        assertEquals(none, recordGameSighting(none, mapOf("INPT" to "32")))
    }

    @Test
    fun `the game hint shows off HDMI when the list has no game mode`() {
        val sdr = picturePanelOf(mapOf("PICL" to sdrApp, "INPT" to "30"))!!
        assertTrue(showsGameHint(sdr, "30", emptyMap()))
        assertTrue(showsGameHint(sdr, "30", mapOf(PictureGroup.SDR to true)))
        // On HDMI it never shows.
        assertFalse(showsGameHint(picturePanelOf(mapOf("PICL" to sdrHdmi, "INPT" to "32"))!!, "32", emptyMap()))
        // A Plus in Dolby Vision: seen on HDMI with no game mode, so there's nothing to miss.
        val dv = picturePanelOf(mapOf("PICL" to dvApp, "INPT" to "30"))!!
        assertFalse(showsGameHint(dv, "30", mapOf(PictureGroup.DOLBY_VISION to false)))
        // The fallback has its own locks; no hint.
        assertFalse(showsGameHint(picturePanelOf(mapOf("PICT" to "Vivid", "INPT" to "30"))!!, "30", emptyMap()))
        assertFalse(showsGameHint(sdr, null, emptyMap()))
    }

    private fun panel(fromProjector: Boolean, group: PictureGroup = PictureGroup.SDR) =
        PicturePanel(group, null, emptyList(), fromProjector)

    @Test
    fun `panelToShow keeps the last card while a reading is missing and the projector is on`() {
        val last = panel(true)
        assertEquals(last, panelToShow(null, last, powerOn = true))
        assertNull(panelToShow(null, null, powerOn = true))
    }

    @Test
    fun `panelToShow shows nothing once the projector is not on`() {
        assertNull(panelToShow(null, panel(true), powerOn = false))
    }

    @Test
    fun `panelToShow keeps the projector's list over a fallback of AWOL's`() {
        val list = panel(true)
        assertEquals(list, panelToShow(panel(false), list, powerOn = true))
        // A newer list, or a fallback with no list before it, is shown as it is.
        val newer = panel(true, PictureGroup.HDR)
        assertEquals(newer, panelToShow(newer, list, powerOn = true))
        val fallback = panel(false)
        assertEquals(fallback, panelToShow(fallback, panel(false), powerOn = true))
        assertEquals(fallback, panelToShow(fallback, null, powerOn = true))
    }
}
