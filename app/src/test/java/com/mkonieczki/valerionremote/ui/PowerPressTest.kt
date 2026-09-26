package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerPressTest {

    @Test
    fun `with a MAC, Power powers on whatever the state`() {
        for (state in listOf(ProjectorAvailability.Off, ProjectorAvailability.Unknown, ProjectorAvailability.On,
            ProjectorAvailability.WakeFailed, ProjectorAvailability.NoNetwork)) {
            assertEquals(state.name, PowerPress.POWER_ON, powerPressAction(state, hasMac = true))
        }
    }

    @Test
    fun `without a MAC, Power asks for it unless the projector is known to be on`() {
        assertEquals(PowerPress.ASK_FOR_MAC, powerPressAction(ProjectorAvailability.Off, hasMac = false))
        assertEquals(PowerPress.ASK_FOR_MAC, powerPressAction(ProjectorAvailability.WakeFailed, hasMac = false))
        // Right after launch, before the first poll: it might be in standby, so ask.
        assertEquals(PowerPress.ASK_FOR_MAC, powerPressAction(ProjectorAvailability.Unknown, hasMac = false))
        assertEquals(PowerPress.POWER_ON, powerPressAction(ProjectorAvailability.On, hasMac = false))
    }

    @Test
    fun `with no network, Power just tries even without a MAC - the banner explains`() {
        // The MAC sheet's "the projector is in standby" would be wrong: the phone is off the network.
        assertEquals(PowerPress.POWER_ON, powerPressAction(ProjectorAvailability.NoNetwork, hasMac = false))
    }

    @Test
    fun `while a code is needed or wrong, Power asks for the code first`() {
        for (hasMac in listOf(true, false)) {
            assertEquals(PowerPress.ASK_FOR_CODE, powerPressAction(ProjectorAvailability.CodeNeeded, hasMac))
            assertEquals(PowerPress.ASK_FOR_CODE, powerPressAction(ProjectorAvailability.CodeWrong, hasMac))
        }
    }

    @Test
    fun `the MAC is asked for after connecting only if none is saved and it hasn't been asked before`() {
        assertTrue(shouldAskForMacAfterConnect(savedMac = null, promptShown = false))
        assertFalse(shouldAskForMacAfterConnect(savedMac = null, promptShown = true))
        assertFalse(shouldAskForMacAfterConnect(savedMac = "00:1a:2b:3c:4d:5e", promptShown = false))
    }

    @Test
    fun `the power key turns the projector off only while it's known to be on`() {
        assertEquals(PowerKeyMode.TURN_OFF, powerKeyMode(ProjectorAvailability.On))
        for (state in ProjectorAvailability.entries.filter { it != ProjectorAvailability.On }) {
            // Unknown included: right after launch, a press should turn it on, the safe way round.
            assertEquals(state.name, PowerKeyMode.TURN_ON, powerKeyMode(state))
        }
    }
}
