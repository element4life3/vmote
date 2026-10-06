package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// An Italian tester's Visionmaster Max (same firmware, V0000.01.00E.Q0718) reports and only
// accepts "Cinema" for the SDR mode the sheet and the user's Max call "Theater"; "%3PICT Theater"
// answers ERR2 there. Its HDR mode is still "HDR Theater".
class CinemaNameTest {

    private val theater = AwolCommands.PICTURE_MODES_SDR.first { it.parameter == "Theater" }

    @Test
    fun `a Cinema reading lights the Theater key`() {
        assertTrue(isActive(theater, mapOf("PICT" to "Cinema")))
        assertTrue(isActive(theater, mapOf("PICT" to "Theater")))
        assertFalse(isActive(theater, mapOf("PICT" to "HDR Theater")))
    }

    @Test
    fun `Cinema counts as an SDR mode`() {
        assertEquals(PictureGroup.SDR, pictureGroupOf("Cinema", null))
    }

    @Test
    fun `the Theater key sends Cinema to a projector that uses that name`() {
        assertEquals("%3PICT Cinema", withPictureModeName(theater, usesCinema = true).code)
        assertEquals("%3PICT Theater", withPictureModeName(theater, usesCinema = false).code)
    }

    @Test
    fun `other keys are never renamed`() {
        val hdrTheater = AwolCommands.PICTURE_MODES_HDR.first { it.parameter == "HDR Theater" }
        assertEquals(hdrTheater, withPictureModeName(hdrTheater, usesCinema = true))
        assertEquals(AwolCommands.VOLUME_UP, withPictureModeName(AwolCommands.VOLUME_UP, usesCinema = true))
    }
}
