package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScenePlanTest {
    private val maxHdrHdmi = mapOf(
        "INPT" to "32", "SINF" to "3840*2160p@24Hz 0 2 0 1 0", "PICT" to "HDR Theater",
        "PICL" to "HDR Vivid,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Theater,FILMMAKER MODE,IMAX Mode",
    )
    private val maxSdrApp = mapOf(
        "INPT" to "30", "SINF" to "1428*1080p@24Hz 0 1 0 0 0", "PICT" to "Sports",
        "PICL" to "Vivid,Standard,Sports,Energy Saving,Theater,FILMMAKER MODE",
    )
    private val plusHdrHdmi = maxHdrHdmi + ("PICL" to "HDR Dynamic,HDR Standard,HDR Sports,HDR Energy Saving,HDR Game,HDR Cinema,FILMMAKER MODE,IMAX Mode")
    private val sports = Scene(
        "Sports",
        modes = mapOf(PictureGroup.SDR to "Sports", PictureGroup.HDR to "HDR Sports", PictureGroup.DOLBY_VISION to "Dolby Vision Game"),
        settings = mapOf("GAMA" to "1", "DYTM" to "2", "CLTP" to "3", "MOTN" to "5", "ASPR" to "3"),
    )

    private fun codes(plan: ScenePlan) = plan.commands.map { it.code }

    @Test
    fun `picture mode goes first, then settings in order, on HDR over HDMI`() {
        val plan = planScene(sports, maxHdrHdmi, usesCinema = false)
        assertEquals(listOf("%3PICT HDR Sports", "%3DYTM 2", "%3CLTP 3", "%3MOTN 5", "%3ASPR 3"), codes(plan))
        assertEquals(emptyList<String>(), plan.skips)
    }

    @Test
    fun `in a built-in app aspect ratio is skipped and reported, gamma applies in SDR`() {
        val plan = planScene(sports, maxSdrApp, usesCinema = false)
        assertEquals(listOf("%3PICT Sports", "%3GAMA 1", "%3CLTP 3", "%3MOTN 5"), codes(plan))
        assertEquals(listOf(SKIP_ASPECT), plan.skips)
    }

    @Test
    fun `a Max name matches a Plus list by its equivalent`() {
        assertEquals("HDR Cinema", matchPictureMode("HDR Theater", parsePictureList(plusHdrHdmi["PICL"])!!))
        assertEquals("Dynamic", matchPictureMode("Vivid", listOf("Dynamic", "Standard")))
        assertEquals("HDR10+ Theater", matchPictureMode("HDR10+ Cinema", listOf("HDR10+ Vivid", "HDR10+ Theater")))
        assertEquals("Theater", matchPictureMode("Cinema", listOf("Theater")))
        assertNull(matchPictureMode("HDR Theater", listOf("Theater")))
        assertNull(matchPictureMode("FILMMAKER MODE", listOf("Vivid")))
    }

    @Test
    fun `a scene saved with standard names switches a Plus`() {
        val movie = Scene("Movie night", modes = mapOf(PictureGroup.HDR to "HDR Theater"))
        assertEquals(listOf("%3PICT HDR Cinema"), codes(planScene(movie, plusHdrHdmi, usesCinema = false)))
    }

    @Test
    fun `a game mode in a built-in app is skipped with the HDMI reason`() {
        val game = Scene("Game", modes = mapOf(PictureGroup.SDR to "PC/Game"), settings = mapOf("MOTN" to "0"))
        val plan = planScene(game, maxSdrApp, usesCinema = false)
        assertEquals(listOf("%3MOTN 0"), codes(plan))
        assertEquals(listOf(SKIP_GAME), plan.skips)
    }

    @Test
    fun `a mode this projector doesn't have is skipped with its name`() {
        val dv = mapOf("INPT" to "32", "SINF" to "3840*2160p@24Hz 0 2 0 4 0", "PICT" to "Dolby Vision Bright", "PICL" to "Dolby Vision Bright,Dolby Vision Dark,Dolby Vision Custom")
        val plan = planScene(sports, dv, usesCinema = false)
        assertEquals(listOf(skipMissingMode(PictureGroup.DOLBY_VISION, "Dolby Vision Game")), plan.skips)
        assertEquals("Picture mode skipped: this projector has no Dolby Vision Game. Edit the scene to pick another.", plan.skips.single())
    }

    @Test
    fun `with no list it falls back to the sheet name and the Cinema switch`() {
        val noList = maxSdrApp - "PICL"
        val movie = Scene("Movie night", modes = mapOf(PictureGroup.SDR to "Theater"))
        assertEquals(listOf("%3PICT Cinema"), codes(planScene(movie, noList, usesCinema = true)))
        assertEquals(listOf("%3PICT Theater"), codes(planScene(movie, noList, usesCinema = false)))
    }

    @Test
    fun `no format known skips the picture mode quietly and still sends the rest`() {
        // HDR10 by SINF, but no PICT and no PICL: pictureGroupOf needs a PICT name or the DV field, so no group.
        val plan = planScene(sports, mapOf("INPT" to "32", "SINF" to "3840*2160p@24Hz 0 2 0 1 0"), usesCinema = false)
        assertEquals(listOf("%3DYTM 2", "%3CLTP 3", "%3MOTN 5", "%3ASPR 3"), codes(plan))
        assertEquals(emptyList<String>(), plan.skips)
    }

    @Test
    fun `a scene with nothing for what's playing sends nothing`() {
        val dvOnly = Scene("DV", modes = mapOf(PictureGroup.DOLBY_VISION to "Dolby Vision Dark"))
        assertEquals(ScenePlan(emptyList(), emptyList()), planScene(dvOnly, maxSdrApp, usesCinema = false))
    }
}
