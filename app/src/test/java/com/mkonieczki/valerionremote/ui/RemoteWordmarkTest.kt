package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteWordmarkTest {

    @Test
    fun `the Remote tab shows the model once it's known`() {
        assertEquals("VISIONMASTER MAX", remoteWordmark("VisionMaster Max"))
        assertEquals("VISIONMASTER PRO2", remoteWordmark("VisionMaster Pro2"))
    }

    @Test
    fun `until then it shows the app's own name, never the projector brand`() {
        // Not "VALERION": VMote isn't an official Valerion app and mustn't look like one.
        assertEquals("VMOTE", remoteWordmark(null))
        assertEquals("VMOTE", remoteWordmark(" "))
    }

    @Test
    fun `the short app name is centred on the screen, a model in the space beside the power key`() {
        // "VMOTE" centred only in the space right of the power key looked off-centre (user,
        // 2026-09-28). A model can be too long to centre on the screen without reaching the key.
        assertEquals(true, wordmarkCentredOnScreen(null))
        assertEquals(true, wordmarkCentredOnScreen(" "))
        assertEquals(false, wordmarkCentredOnScreen("VisionMaster Max"))
    }
}
