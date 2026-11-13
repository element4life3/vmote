package com.mkonieczki.valerionremote.ui
import kotlin.test.Test
import kotlin.test.assertEquals


class SetupSheetsTest {

    @Test
    fun `after first connecting - the MAC sheet explains it's a one-time step`() {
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
    fun `from Power - the MAC sheet saves and turns it on`() {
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
    fun `from the Status tab - the MAC sheet is neutral`() {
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

    @Test
    fun `scan view wording`() {
        assertEquals("Point the camera at \"Device MAC address\" on the projector's Status page.", SCAN_BODY)
        assertEquals(
            "Which one is the Device MAC address?" to
                "VMote found more than one address. Pick the one labeled Device MAC address, not the Bluetooth address.",
            chooseMacCopy(),
        )
        assertEquals(
            "The text reader isn't available yet. Try again in a minute, or type the address.",
            READER_UNAVAILABLE_MESSAGE,
        )
    }

    @Test
    fun `camera refused - ask again while Android will - then send to settings`() {
        val message = "VMote needs the camera to read the address. The picture never leaves your device."
        assertEquals(message to "Allow camera", cameraBlockedCopy(canAsk = true))
        assertEquals(message to "Open settings", cameraBlockedCopy(canAsk = false))
    }

    @Test
    fun `the MAC sheet says waking needs Wi-Fi`() {
        // AWOL support (2026-09-29): the Max has Wake-on-Wi-Fi, not Wake-on-LAN.
        assertEquals("Waking only works when the projector is on Wi-Fi, not a network cable.", WAKE_NEEDS_WIFI_NOTE)
    }
}
