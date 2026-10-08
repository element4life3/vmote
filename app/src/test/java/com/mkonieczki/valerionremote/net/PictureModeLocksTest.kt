package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureModeLocksTest {
    private fun mode(group: PictureGroup, label: String) = group.modes.first { it.label == label }

    private val hdmi1 = "31"
    private val home = "30"

    @Test
    fun `a mode in the group that's playing is not locked`() {
        assertNull(pictureModeLock(mode(PictureGroup.HDR, "Theater"), PictureGroup.HDR, hdmi1))
        assertNull(pictureModeLock(mode(PictureGroup.SDR, "Theater"), PictureGroup.SDR, home))
    }

    @Test
    fun `a mode in another group is locked, naming what it needs`() {
        assertEquals(
            "SDR modes only work while SDR is playing",
            pictureModeLock(mode(PictureGroup.SDR, "Theater"), PictureGroup.DOLBY_VISION, hdmi1),
        )
        assertEquals(
            "HDR modes only work while HDR is playing",
            pictureModeLock(mode(PictureGroup.HDR, "Theater"), PictureGroup.DOLBY_VISION, hdmi1),
        )
        assertEquals(
            "HDR10+ modes only work while HDR10+ is playing",
            pictureModeLock(mode(PictureGroup.HDR10_PLUS, "Vivid"), PictureGroup.SDR, hdmi1),
        )
        assertEquals(
            "Dolby Vision modes only work while Dolby Vision is playing",
            pictureModeLock(mode(PictureGroup.DOLBY_VISION, "Dark"), PictureGroup.HDR, hdmi1),
        )
    }

    @Test
    fun `nothing is locked by group when what's playing is unknown`() {
        PictureGroup.entries.forEach { group ->
            group.modes.forEach { assertNull(pictureModeLock(it, nowPlaying = null, input = hdmi1)) }
        }
    }

    @Test
    fun `game modes are locked off HDMI - the built-in apps refused all of them`() {
        val gameModes = listOf(
            mode(PictureGroup.SDR, "PC/Game") to PictureGroup.SDR,
            mode(PictureGroup.HDR, "Game") to PictureGroup.HDR,
            mode(PictureGroup.HDR10_PLUS, "Game") to PictureGroup.HDR10_PLUS,
            mode(PictureGroup.DOLBY_VISION, "Game") to PictureGroup.DOLBY_VISION,
        )
        gameModes.forEach { (command, group) ->
            assertEquals(command.label, "Game modes only work with an HDMI source", pictureModeLock(command, group, home))
            // On HDMI they were never measured refused, so they stay open.
            assertNull(command.label, pictureModeLock(command, group, hdmi1))
            // No input reading: don't guess.
            assertNull(command.label, pictureModeLock(command, group, input = null))
        }
    }

    @Test
    fun `the other-group reason wins over the game one`() {
        assertEquals(
            "SDR modes only work while SDR is playing",
            pictureModeLock(mode(PictureGroup.SDR, "PC/Game"), PictureGroup.HDR, home),
        )
    }

    @Test
    fun `a refused picture mode reads as a sentence, not the raw error`() {
        val refused = AwolResponse.Error("%3", "PICT", "ERR2", "Invalid parameter")
        assertEquals(ReplyEffect.ShowError(PICTURE_MODE_REFUSED_MESSAGE), replyEffect(refused, SentKind.SETTING))
    }
}
