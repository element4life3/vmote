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
}
