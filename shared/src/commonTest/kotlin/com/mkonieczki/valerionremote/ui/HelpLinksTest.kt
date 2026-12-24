package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HelpLinksTest {

    @Test
    fun `no topic opens the top of the help page`() {
        assertEquals("https://michaelkonieczki.com/vmote/help", helpUrl())
    }

    // The ids are the website's (vmote/help/index.html): a change here must match one there.
    @Test
    fun `each topic opens its section of the help page`() {
        assertEquals("https://michaelkonieczki.com/vmote/help#connect", helpUrl(HelpTopic.CantFindOrConnect))
        assertEquals("https://michaelkonieczki.com/vmote/help#busy", helpUrl(HelpTopic.AnotherDevice))
        assertEquals("https://michaelkonieczki.com/vmote/help#power-on", helpUrl(HelpTopic.WontTurnOn))
        assertEquals("https://michaelkonieczki.com/vmote/help#code", helpUrl(HelpTopic.SecurityCode))
    }

    @Test
    fun `no help key while nothing is wrong`() {
        assertNull(bannerHelpTopic(ProjectorAvailability.Unknown))
        assertNull(bannerHelpTopic(ProjectorAvailability.On))
        assertNull(bannerHelpTopic(ProjectorAvailability.Off))
        // Not even when the address refused: nobody has pressed Power yet.
        assertNull(bannerHelpTopic(ProjectorAvailability.Off, refused = true))
        assertNull(bannerHelpTopic(ProjectorAvailability.Waking))
    }

    @Test
    fun `a missing security code has Enter code and needs no help key`() {
        assertNull(bannerHelpTopic(ProjectorAvailability.CodeNeeded))
    }

    @Test
    fun `can't reach opens the connecting section`() {
        assertEquals(HelpTopic.CantFindOrConnect, bannerHelpTopic(ProjectorAvailability.NoNetwork))
    }

    @Test
    fun `a failed wake opens the power on section - refused or not`() {
        assertEquals(HelpTopic.WontTurnOn, bannerHelpTopic(ProjectorAvailability.WakeFailed))
        assertEquals(HelpTopic.WontTurnOn, bannerHelpTopic(ProjectorAvailability.WakeFailed, refused = true))
    }

    @Test
    fun `a wrong code opens the security code section`() {
        assertEquals(HelpTopic.SecurityCode, bannerHelpTopic(ProjectorAvailability.CodeWrong))
    }

    @Test
    fun `busy opens the another device section`() {
        assertEquals(HelpTopic.AnotherDevice, bannerHelpTopic(ProjectorAvailability.Busy))
    }
}
