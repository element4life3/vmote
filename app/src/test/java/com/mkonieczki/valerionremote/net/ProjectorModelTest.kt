package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectorModelTest {

    @Test
    fun `the product name query is the documented one`() {
        assertEquals("%1INF2 ?", AwolCommands.PRODUCT_NAME_QUERY.code)
    }

    @Test
    fun `the model comes from the product name reply`() {
        // What the user's Visionmaster Max answered on 2026-09-25.
        assertEquals("VisionMaster Max", productModelOf(AwolResponse.Success("%1", "INF2", "VisionMaster Max")))
        assertEquals("VisionMaster Pro2", productModelOf(AwolResponse.Success("%1", "INF2", " VisionMaster Pro2 ")))
    }

    @Test
    fun `other replies, errors and blanks give no model`() {
        assertNull(productModelOf(AwolResponse.Success("%1", "NAME", "Valerion Visionmaster")))
        assertNull(productModelOf(AwolResponse.Success("%1", "INF2", "  ")))
        assertNull(productModelOf(AwolResponse.Success("%1", "INF2", "OK")))
        assertNull(productModelOf(AwolResponse.Error("%1", "INF2", "ERR3", "Command not available")))
        assertNull(productModelOf(AwolResponse.Unrecognized("garbage")))
    }
}
