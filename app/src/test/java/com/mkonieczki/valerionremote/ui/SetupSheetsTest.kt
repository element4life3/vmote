package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SetupSheetsTest {

    @Test
    fun `after first connecting, the MAC sheet explains it's a one-time step`() {
        assertEquals(
            MacSheetCopy(
                title = "Turn it on from VMote",
                body = "To wake the projector from standby, VMote needs its MAC address. You only do this once.",
                dismissLabel = "Not now",
                saveLabel = "Save",
            ),
            macSheetCopy(MacPromptReason.FIRST_CONNECTION),
        )
    }

    @Test
    fun `from Power, the MAC sheet saves and turns it on`() {
        assertEquals(
            MacSheetCopy(
                title = "Add the MAC address to turn it on",
                body = "The projector is in standby, so VMote wakes it using its MAC address.",
                dismissLabel = "Cancel",
                saveLabel = "Save and turn on",
            ),
            macSheetCopy(MacPromptReason.POWER),
        )
    }

    @Test
    fun `from the Status tab, the MAC sheet is neutral`() {
        assertEquals(
            MacSheetCopy(
                title = "MAC address",
                body = "Power On wakes the projector from standby using its MAC address.",
                dismissLabel = "Cancel",
                saveLabel = "Save",
            ),
            macSheetCopy(MacPromptReason.SETTINGS),
        )
    }

    @Test
    fun `the code sheet says the projector has a code only when the projector asked for it`() {
        assertEquals(
            "This projector has an AWOL Link security code. VMote will remember it.",
            securityCodeSheetBody(fromSettings = false),
        )
        assertEquals(
            "If the projector has an AWOL Link security code, enter it here. VMote will remember it.",
            securityCodeSheetBody(fromSettings = true),
        )
    }
}
