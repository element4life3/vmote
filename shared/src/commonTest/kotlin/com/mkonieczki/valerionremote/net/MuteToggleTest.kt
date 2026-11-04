package com.mkonieczki.valerionremote.net
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue


// %1AVMT verified on the user's Visionmaster Max (2026-10-03): the query answers 21 when muted and
// 20 when not, follows %1AVMT 21/20 at once, and also follows a mute from the projector's own remote.
class MuteToggleTest {

    @Test
    fun `the projector's reading decides what the Sound key shows`() {
        assertTrue(shownMuted(reading = "21", pending = null))
        assertFalse(shownMuted(reading = "20", pending = null))
    }

    @Test
    fun `with no reading yet it shows sound on - so a tap mutes like the old top half`() {
        assertFalse(shownMuted(reading = null, pending = null))
        assertFalse(shownMuted(reading = "ERR3", pending = null))
    }

    @Test
    fun `a tap shows its new state at once - before the projector confirms`() {
        assertTrue(shownMuted(reading = "20", pending = true))
        assertFalse(shownMuted(reading = "21", pending = false))
    }

    @Test
    fun `a tap sends the opposite of what is shown`() {
        assertEquals(AwolCommands.MUTE_ON, muteToggle(shownMuted = false))
        assertEquals(AwolCommands.MUTE_OFF, muteToggle(shownMuted = true))
    }

    // On a Visionmaster Max, volume 0 reads as muted and %1AVMT 20 can't unmute it (there's no
    // level to restore); one volume-up step does, as the projector's own remote does (2026-11-04).
    @Test
    fun `an unmute the projector didn't take is followed by one volume-up step`() {
        assertEquals(AwolCommands.VOLUME_UP, unmuteFollowUp(sent = AwolCommands.MUTE_OFF, readingAfter = "21"))
    }

    @Test
    fun `an unmute that worked needs nothing more`() {
        assertNull(unmuteFollowUp(sent = AwolCommands.MUTE_OFF, readingAfter = "20"))
    }

    @Test
    fun `a mute is never followed up`() {
        assertNull(unmuteFollowUp(sent = AwolCommands.MUTE_ON, readingAfter = "20"))
        assertNull(unmuteFollowUp(sent = AwolCommands.MUTE_ON, readingAfter = "21"))
    }

    @Test
    fun `no answer or an error sends nothing more`() {
        assertNull(unmuteFollowUp(sent = AwolCommands.MUTE_OFF, readingAfter = null))
        assertNull(unmuteFollowUp(sent = AwolCommands.MUTE_OFF, readingAfter = "ERR3"))
    }
}
