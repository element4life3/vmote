package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// %1AVMT verified on the user's Visionmaster Max (2026-10-03): the query answers 21 when muted and
// 20 when not, follows %1AVMT 21/20 at once, and also follows a mute from the projector's own remote.
class MuteToggleTest {

    @Test
    fun `the projector's reading decides what the Sound key shows`() {
        assertTrue(shownMuted(reading = "21", pending = null))
        assertFalse(shownMuted(reading = "20", pending = null))
    }

    @Test
    fun `with no reading yet it shows sound on, so a tap mutes like the old top half`() {
        assertFalse(shownMuted(reading = null, pending = null))
        assertFalse(shownMuted(reading = "ERR3", pending = null))
    }

    @Test
    fun `a tap shows its new state at once, before the projector confirms`() {
        assertTrue(shownMuted(reading = "20", pending = true))
        assertFalse(shownMuted(reading = "21", pending = false))
    }

    @Test
    fun `a tap sends the opposite of what is shown`() {
        assertEquals(AwolCommands.MUTE_ON, muteToggle(shownMuted = false))
        assertEquals(AwolCommands.MUTE_OFF, muteToggle(shownMuted = true))
    }
}
