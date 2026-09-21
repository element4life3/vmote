package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

// What to do when a command fails and a fresh search comes back. The projector's address
// changed from .77 to .68 over a weekend in standby, which left the app sending commands to
// an address nothing answers on while still showing "Connected".
class AddressRecoveryTest {

    private fun projector(ip: String, name: String = "VisionMaster Max x Valerion Visionmaster") =
        DiscoveredProjector(ip, "%2ACKN=$name")

    @Test
    fun `the only projector found at a new address is reconnected to`() {
        assertEquals(
            Recovery.Reconnect("192.168.68.68"),
            recoveryFor("192.168.68.77", listOf(projector("192.168.68.68")))
        )
    }

    @Test
    fun `nothing found means the projector is unreachable, not moved`() {
        // Standby, wrong network, or Wi-Fi off — reconnecting somewhere else would be a guess.
        assertEquals(Recovery.GiveUp, recoveryFor("192.168.68.77", emptyList()))
    }

    @Test
    fun `an answer from the current address means the address is fine`() {
        // The command failed for some other reason; switching addresses would hide that.
        assertEquals(
            Recovery.GiveUp,
            recoveryFor("192.168.68.77", listOf(projector("192.168.68.77")))
        )
    }

    @Test
    fun `several projectors including the current address leave it alone`() {
        assertEquals(
            Recovery.GiveUp,
            recoveryFor(
                "192.168.68.77",
                listOf(projector("192.168.68.77"), projector("192.168.68.90", "Bedroom"))
            )
        )
    }

    @Test
    fun `several projectors and none at the current address is the user's choice`() {
        val found = listOf(projector("192.168.68.68"), projector("192.168.68.90", "Bedroom"))
        assertEquals(Recovery.Choose(found), recoveryFor("192.168.68.77", found))
    }
}
