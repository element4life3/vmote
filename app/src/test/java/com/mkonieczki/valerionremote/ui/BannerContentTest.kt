package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BannerContentTest {

    @Test
    fun `no banner while Unknown or On`() {
        assertNull(bannerContent(ProjectorAvailability.Unknown))
        assertNull(bannerContent(ProjectorAvailability.On))
    }

    @Test
    fun `off says it's off or in standby`() {
        assertEquals(
            BannerContent("Projector is off", "or in standby"),
            bannerContent(ProjectorAvailability.Off),
        )
    }

    @Test
    fun `no network points at the Wi-Fi`() {
        assertEquals(
            BannerContent("Can't reach the projector", "Check you're on the same Wi-Fi"),
            bannerContent(ProjectorAvailability.NoNetwork),
        )
    }

    @Test
    fun `waking shows a spinner, not the warning tone`() {
        val content = bannerContent(ProjectorAvailability.Waking)
        assertEquals(BannerContent("Waking the projector…", "This takes a few seconds", spinner = true), content)
        assertFalse(content!!.warning)
    }

    @Test
    fun `wake failed is the warning tone and says to use the projector's own remote`() {
        val content = bannerContent(ProjectorAvailability.WakeFailed)
        assertEquals(
            BannerContent(
                "Couldn't wake it",
                "Turn it on with its own remote once, then try again",
                warning = true,
            ),
            content,
        )
    }

    @Test
    fun `wake failed with no MAC is the warning tone and points at Status`() {
        val content = bannerContent(ProjectorAvailability.WakeFailedNoMac)
        assertEquals(
            BannerContent(
                "Couldn't wake it",
                "Add the projector's MAC address under Status so the app can wake it",
                warning = true,
            ),
            content,
        )
    }

    @Test
    fun `the Remote tab's banner never has a button`() {
        for (state in ProjectorAvailability.entries) {
            assertNull(bannerButton(state, isRemoteTab = true))
        }
    }

    @Test
    fun `off offers Power On, wake failed offers Try again, both call Power On`() {
        assertEquals(BannerButton("Power On", BannerButtonAction.PowerOn), bannerButton(ProjectorAvailability.Off, isRemoteTab = false))
        assertEquals(BannerButton("Try again", BannerButtonAction.PowerOn), bannerButton(ProjectorAvailability.WakeFailed, isRemoteTab = false))
    }

    @Test
    fun `wake failed with no MAC offers to open Status instead`() {
        assertEquals(
            BannerButton("Open Status", BannerButtonAction.OpenStatus),
            bannerButton(ProjectorAvailability.WakeFailedNoMac, isRemoteTab = false),
        )
    }

    @Test
    fun `no button while Unknown, On, No network or Waking`() {
        assertNull(bannerButton(ProjectorAvailability.Unknown, isRemoteTab = false))
        assertNull(bannerButton(ProjectorAvailability.On, isRemoteTab = false))
        assertNull(bannerButton(ProjectorAvailability.NoNetwork, isRemoteTab = false))
        assertNull(bannerButton(ProjectorAvailability.Waking, isRemoteTab = false))
    }

    @Test
    fun `the Power key pulses only for Off, WakeFailed and WakeFailedNoMac`() {
        assertTrue(powerKeyPulses(ProjectorAvailability.Off))
        assertTrue(powerKeyPulses(ProjectorAvailability.WakeFailed))
        assertTrue(powerKeyPulses(ProjectorAvailability.WakeFailedNoMac))
        assertFalse(powerKeyPulses(ProjectorAvailability.Unknown))
        assertFalse(powerKeyPulses(ProjectorAvailability.On))
        assertFalse(powerKeyPulses(ProjectorAvailability.NoNetwork))
        assertFalse(powerKeyPulses(ProjectorAvailability.Waking))
    }
}
