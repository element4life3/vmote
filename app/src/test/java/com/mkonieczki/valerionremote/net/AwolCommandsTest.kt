package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AwolCommandsTest {

    @Test
    fun `power commands use the documented AWOL Link codes`() {
        assertEquals("%1POWR 1", AwolCommands.POWER_ON.code)
        assertEquals("%1POWR 0", AwolCommands.POWER_STANDBY.code)
        assertEquals("%1POWR 2", AwolCommands.POWER_OFF.code)
    }

    @Test
    fun `volumeSet builds an absolute volume command within range`() {
        assertEquals("%3VOLM 42", AwolCommands.volumeSet(42).code)
    }

    @Test
    fun `volumeSet rejects out-of-range values`() {
        assertThrows(IllegalArgumentException::class.java) { AwolCommands.volumeSet(101) }
        assertThrows(IllegalArgumentException::class.java) { AwolCommands.volumeSet(-1) }
    }

    @Test
    fun `laserLuminance builds a command within the 0 to 10 range`() {
        assertEquals("%3LASL 7", AwolCommands.laserLuminance(7).code)
    }

    @Test
    fun `laserLuminance rejects out-of-range values`() {
        assertThrows(IllegalArgumentException::class.java) { AwolCommands.laserLuminance(11) }
    }

    @Test
    fun `picture mode groups have the expected sizes`() {
        assertEquals(7, AwolCommands.PICTURE_MODES_SDR.size)
        assertEquals(7, AwolCommands.PICTURE_MODES_HDR.size)
        assertEquals(4, AwolCommands.PICTURE_MODES_HDR10_PLUS.size)
        assertEquals(4, AwolCommands.PICTURE_MODES_DOLBY_VISION.size)
    }
}
