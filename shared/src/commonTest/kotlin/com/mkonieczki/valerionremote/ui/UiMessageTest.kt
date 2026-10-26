package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UiMessageTest {

    @Test
    fun `presses go through while Unknown or On`() {
        assertNull(blockedPressMessage(ProjectorAvailability.Unknown))
        assertNull(blockedPressMessage(ProjectorAvailability.On))
    }

    @Test
    fun `off - waking or wake failed asks for Power On`() {
        val expected = UiMessage("Turn the projector on first", UiAction.PowerOn)
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.Off))
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.Waking))
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.WakeFailed))
    }

    @Test
    fun `a security code problem asks for the code`() {
        val expected = UiMessage("Enter the projector's security code first", UiAction.EnterCode)
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.CodeNeeded))
        assertEquals(expected, blockedPressMessage(ProjectorAvailability.CodeWrong))
    }

    @Test
    fun `busy says another device has the projector - with no action`() {
        // Power On can't help: the projector is there, just talking to someone else.
        assertEquals(
            UiMessage("Another device is using the projector"),
            blockedPressMessage(ProjectorAvailability.Busy),
        )
    }

    @Test
    fun `no network points at the Wi-Fi - with no action`() {
        assertEquals(
            UiMessage("Connect to the same Wi-Fi as the projector"),
            blockedPressMessage(ProjectorAvailability.NoNetwork)
        )
    }

    @Test
    fun `a message exactly when presses are blocked`() {
        for (availability in ProjectorAvailability.entries) {
            assertEquals(availability.blocksPresses, blockedPressMessage(availability) != null, availability.name)
        }
    }

    @Test
    fun `a background reconnect says where it's connected now - with no action`() {
        assertEquals(
            UiMessage("Now connected to the projector at 192.168.68.69"),
            backgroundReconnectMessage("192.168.68.69")
        )
    }

    @Test
    fun `a quick tap on the lit power key explains how to turn it off`() {
        assertEquals(UiMessage("Hold the power button to turn the projector off"), holdToTurnOffMessage)
    }
}
