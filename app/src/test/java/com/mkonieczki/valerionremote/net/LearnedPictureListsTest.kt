package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LearnedPictureListsTest {
    private val sdrApp = listOf("Vivid", "Standard", "Sports", "Energy Saving", "Theater", "FILMMAKER MODE")
    private val sdrHdmi = listOf("Vivid", "Standard", "Sports", "Energy Saving", "PC/Game", "Theater", "FILMMAKER MODE")

    @Test
    fun `lists round-trip`() {
        val lists = mapOf(PictureGroup.SDR to sdrHdmi, PictureGroup.DOLBY_VISION to listOf("Dolby Vision Bright", "Dolby Vision Dark"))
        assertEquals(lists, decodeLearnedLists(encodeLearnedLists(lists)))
        assertEquals(emptyMap<PictureGroup, List<String>>(), decodeLearnedLists(null))
        assertEquals(emptyMap<PictureGroup, List<String>>(), decodeLearnedLists("NOPE=x\nSDR="))
    }

    @Test
    fun `a list is recorded under its format, and a later longer one adds its new names in place`() {
        val once = recordLearnedList(emptyMap(), mapOf("PICL" to sdrApp.joinToString(",")))
        assertEquals(mapOf(PictureGroup.SDR to sdrApp), once)
        val twice = recordLearnedList(once, mapOf("PICL" to sdrHdmi.joinToString(",")))
        assertEquals(sdrHdmi, twice[PictureGroup.SDR])
        assertSame(twice, recordLearnedList(twice, mapOf("PICL" to sdrApp.joinToString(","))))
        assertSame(twice, recordLearnedList(twice, emptyMap()))
    }

    @Test
    fun `the editor shows learned names, else AWOL's`() {
        val plus = mapOf(PictureGroup.HDR to listOf("HDR Dynamic", "HDR Cinema"))
        assertEquals(listOf("HDR Dynamic", "HDR Cinema"), editorModes(PictureGroup.HDR, plus))
        assertEquals(PictureGroup.DOLBY_VISION.modes.map { it.parameter }, editorModes(PictureGroup.DOLBY_VISION, plus))
    }

    @Test
    fun `rewrite only touches names missing from the list`() {
        val scenes = listOf(
            Scene("A", modes = mapOf(PictureGroup.HDR to "HDR Theater", PictureGroup.SDR to "Vivid")),
            Scene("B", modes = mapOf(PictureGroup.HDR to "HDR Standard")),
            Scene("C", modes = mapOf(PictureGroup.HDR to "HDR Game")),
        )
        val plusHdr = listOf("HDR Dynamic", "HDR Standard", "HDR Cinema", "FILMMAKER MODE")
        assertEquals(
            listOf(
                Scene("A", modes = mapOf(PictureGroup.HDR to "HDR Cinema", PictureGroup.SDR to "Vivid")),
                scenes[1],
                scenes[2], // no equivalent: kept, skipped with a message at tap time
            ),
            rewriteScenesForList(scenes, PictureGroup.HDR, plusHdr),
        )
    }
}
