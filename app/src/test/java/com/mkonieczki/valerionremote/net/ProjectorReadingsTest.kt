package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Everything the redesigned tabs decide from the projector's replies: which key is lit, which
// picture-mode group is playing, what one −/+ press sends, and when a reading is too old to trust.
class ProjectorReadingsTest {

    @Test
    fun `a command's name and parameter are split out of its code`() {
        assertEquals("PICT", AwolCommands.PICTURE_MODES_DOLBY_VISION[1].commandName)
        assertEquals("Dolby Vision Dark", AwolCommands.PICTURE_MODES_DOLBY_VISION[1].parameter)
        assertEquals("INPT", AwolCommands.INPUT_HDMI1.commandName)
        assertEquals("31", AwolCommands.INPUT_HDMI1.parameter)
        assertEquals("", AwolCommands.SEARCH.parameter)
    }

    @Test
    fun `a setting's query asks for the same thing`() {
        assertEquals("%1INPT ?", AwolCommands.INPUT_HDMI1.query.code)
        assertEquals("%3LASL ?", AwolCommands.laserLuminance(7).query.code)
        assertEquals("%3PICT ?", AwolCommands.PICTURE_MODES_SDR[0].query.code)
    }

    @Test
    fun `a key is lit when the reading matches its parameter`() {
        val readings = mapOf("PICT" to "Dolby Vision Dark", "ENBL" to "2", "INPT" to "30")
        assertTrue(isActive(AwolCommands.PICTURE_MODES_DOLBY_VISION[1], readings))
        assertFalse(isActive(AwolCommands.PICTURE_MODES_DOLBY_VISION[0], readings))
        assertTrue(isActive(AwolCommands.ENHANCED_BLACK_LEVELS[2], readings))
        assertTrue(isActive(AwolCommands.INPUT_HOME, readings))
        assertFalse(isActive(AwolCommands.INPUT_HDMI1, readings))
    }

    @Test
    fun `nothing is lit without a reading, and queries are never lit`() {
        assertFalse(isActive(AwolCommands.INPUT_HOME, emptyMap()))
        assertFalse(isActive(AwolCommands.INPUT_QUERY, mapOf("INPT" to "?")))
    }

    @Test
    fun `the picture-mode group comes from the mode's name`() {
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf("Dolby Vision Dark", null))
        assertEquals(PictureGroup.HDR10_PLUS, pictureGroupOf("HDR10+ Game", null))
        assertEquals(PictureGroup.HDR, pictureGroupOf("HDR Theater", null))
        assertEquals(PictureGroup.HDR, pictureGroupOf("IMAX Mode", null))
        assertEquals(PictureGroup.SDR, pictureGroupOf("Theater", null))
        assertEquals(PictureGroup.SDR, pictureGroupOf("FILMMAKER MODE", null))
    }

    @Test
    fun `without a picture mode, Dolby Vision is recognised from the signal`() {
        // HDR format field 4 = Dolby Vision, confirmed on the user's projector 2026-09-23.
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf(null, "3840*2160p@25Hz 3 2 0 4 0"))
        assertEquals(PictureGroup.DOLBY_VISION, pictureGroupOf("Something new", "3840*2160p@25Hz 3 2 0 4 0"))
    }

    @Test
    fun `an unknown group is null rather than a guess`() {
        assertNull(pictureGroupOf(null, null))
        assertNull(pictureGroupOf(null, "3840*2160p@60Hz 1 10 2 1 1"))
        assertNull(pictureGroupOf("Something new", null))
    }

    @Test
    fun `every picture group lists the matching commands`() {
        assertEquals(AwolCommands.PICTURE_MODES_SDR, PictureGroup.SDR.modes)
        assertEquals(AwolCommands.PICTURE_MODES_DOLBY_VISION, PictureGroup.DOLBY_VISION.modes)
        assertEquals("HDR10+", PictureGroup.HDR10_PLUS.label)
    }

    @Test
    fun `a luminance press moves one step`() {
        assertEquals(8, steppedLuminance("7", +1))
        assertEquals(6, steppedLuminance("7", -1))
    }

    @Test
    fun `a luminance press at the end of the range sends nothing`() {
        assertNull(steppedLuminance("10", +1))
        assertNull(steppedLuminance("0", -1))
    }

    @Test
    fun `a luminance press with no reading sends nothing`() {
        assertNull(steppedLuminance(null, +1))
        assertNull(steppedLuminance("ERR3", +1))
    }

    @Test
    fun `readings older than ten seconds are dropped`() {
        val readings = mapOf(
            "INPT" to Reading("31", receivedAtMs = 0L),
            "PICT" to Reading("Vivid", receivedAtMs = 1L),
        )
        assertEquals(readings, pruneStale(readings, nowMs = 10_000L))
        assertEquals(setOf("PICT"), pruneStale(readings, nowMs = 10_001L).keys)
    }

    @Test
    fun `a set followed by its requery routes SETTING then QUERY`() {
        val router = ReplyRouter()
        router.sent("PICT", SentKind.SETTING)
        router.sent("PICT", SentKind.QUERY)
        assertEquals(SentKind.SETTING, router.reply("PICT"))
        assertEquals(SentKind.QUERY, router.reply("PICT"))
    }

    @Test
    fun `a reply with nothing outstanding is null`() {
        val router = ReplyRouter()
        assertNull(router.reply("PICT"))
    }

    @Test
    fun `unsent removes the matching kind, not the whole queue`() {
        val router = ReplyRouter()
        router.sent("PICT", SentKind.QUERY)
        router.sent("PICT", SentKind.SETTING)
        router.unsent("PICT", SentKind.QUERY)
        assertEquals(SentKind.SETTING, router.reply("PICT"))
        assertNull(router.reply("PICT"))
    }

    @Test
    fun `each command name has its own queue`() {
        val router = ReplyRouter()
        router.sent("PICT", SentKind.QUERY)
        router.sent("INPT", SentKind.SETTING)
        assertEquals(SentKind.SETTING, router.reply("INPT"))
        assertEquals(SentKind.QUERY, router.reply("PICT"))
    }

    @Test
    fun `clear empties every queue`() {
        val router = ReplyRouter()
        router.sent("PICT", SentKind.QUERY)
        router.sent("INPT", SentKind.SETTING)
        router.clear()
        assertNull(router.reply("PICT"))
        assertNull(router.reply("INPT"))
    }

    @Test
    fun `a query whose reply was lost doesn't shift attribution`() {
        var now = 0L
        val router = ReplyRouter(now = { now })
        router.sent("POWR", SentKind.QUERY)
        now = 5_000L
        router.sent("POWR", SentKind.SETTING)
        now = 5_010L
        assertEquals(SentKind.SETTING, router.reply("POWR"))
        assertNull(router.reply("POWR"))
    }

    @Test
    fun `a send younger than the reply timeout is still matched`() {
        var now = 0L
        val router = ReplyRouter(now = { now })
        router.sent("PICT", SentKind.QUERY)
        now = 2_999L
        assertEquals(SentKind.QUERY, router.reply("PICT"))
    }

    @Test
    fun `unsent with two sends of the same kind removes the newest`() {
        var now = 0L
        val router = ReplyRouter(now = { now })
        router.sent("PICT", SentKind.SETTING)
        now = 10L
        router.sent("PICT", SentKind.SETTING)
        router.unsent("PICT", SentKind.SETTING)
        // The one left is the older send (t=0), so at t=3_005 it has timed out. Had the newest
        // (t=10) survived instead, it would still be within the timeout and match.
        now = 3_005L
        assertNull(router.reply("PICT"))
    }

    @Test
    fun `unsent leaves one send of the same kind to answer`() {
        var now = 0L
        val router = ReplyRouter(now = { now })
        router.sent("PICT", SentKind.SETTING)
        now = 10L
        router.sent("PICT", SentKind.SETTING)
        router.unsent("PICT", SentKind.SETTING)
        assertEquals(SentKind.SETTING, router.reply("PICT"))
        assertNull(router.reply("PICT"))
    }

    @Test
    fun `a background query's error is forgotten silently`() {
        val error = AwolResponse.Error("%3", "LASL", "ERR3", "Command not available")
        assertEquals(ReplyEffect.Forget("LASL"), replyEffect(error, SentKind.QUERY))
    }

    @Test
    fun `a setting's error is shown`() {
        val error = AwolResponse.Error("%3", "LASL", "ERR2", "Invalid parameter")
        assertEquals(ReplyEffect.ShowError("LASL: Invalid parameter"), replyEffect(error, SentKind.SETTING))
    }

    @Test
    fun `an error nothing was waiting for is shown`() {
        val error = AwolResponse.Error("%1", "POWR", "ERR4", "Device malfunction")
        assertEquals(ReplyEffect.ShowError("POWR: Device malfunction"), replyEffect(error, null))
    }

    @Test
    fun `an OK acknowledgement is not a reading`() {
        val ok = AwolResponse.Success("%3", "PICT", "OK")
        assertEquals(ReplyEffect.Ignore, replyEffect(ok, SentKind.SETTING))
        assertEquals(ReplyEffect.Ignore, replyEffect(ok, null))
    }

    @Test
    fun `a value is stored whatever it answered`() {
        val value = AwolResponse.Success("%3", "PICT", "Vivid")
        assertEquals(ReplyEffect.Store("PICT", "Vivid"), replyEffect(value, SentKind.QUERY))
        assertEquals(ReplyEffect.Store("PICT", "Vivid"), replyEffect(value, SentKind.SETTING))
        assertEquals(ReplyEffect.Store("PICT", "Vivid"), replyEffect(value, null))
    }

    @Test
    fun `an unrecognized line is ignored`() {
        assertEquals(ReplyEffect.Ignore, replyEffect(AwolResponse.Unrecognized("garbage"), null))
    }
}
