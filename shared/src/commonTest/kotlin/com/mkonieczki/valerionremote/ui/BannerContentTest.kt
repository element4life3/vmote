package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.ProjectorAvailability
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun `waking shows a spinner - not the warning tone`() {
        val content = bannerContent(ProjectorAvailability.Waking)
        assertEquals(BannerContent("Waking the projector…", "This takes a few seconds", spinner = true), content)
        assertFalse(content!!.warning)
    }

    @Test
    fun `wake failed is the warning tone and covers both off and AWOL Link`() {
        // Nothing answering can be deep standby or AWOL Link not answering: it must not claim either.
        assertEquals(
            BannerContent(
                "Projector didn't answer",
                "If it's off, use its own remote. If it's on, check AWOL Link.",
                warning = true,
            ),
            bannerContent(ProjectorAvailability.WakeFailed),
        )
    }

    @Test
    fun `wake failed after a refusal points at AWOL Link first - still allowing it's off`() {
        // A stale address taken by another device refuses too, while the projector sleeps.
        assertEquals(
            BannerContent(
                "Projector didn't answer",
                "Check AWOL Link is on, or wake it with its own remote",
                warning = true,
            ),
            bannerContent(ProjectorAvailability.WakeFailed, refused = true),
        )
    }

    @Test
    fun `off after a refusal doesn't claim it's off`() {
        assertEquals(
            BannerContent("Can't connect", "It's off, or AWOL Link is turned off"),
            bannerContent(ProjectorAvailability.Off, refused = true),
        )
    }

    @Test
    fun `refused changes only the Off and WakeFailed wording`() {
        for (state in ProjectorAvailability.entries) {
            if (state == ProjectorAvailability.Off || state == ProjectorAvailability.WakeFailed) continue
            assertEquals(bannerContent(state), bannerContent(state, refused = true), "$state")
        }
    }

    @Test
    fun `the Remote tab's banner has no button for Off or WakeFailed`() {
        assertNull(bannerButton(ProjectorAvailability.Off, AppTab.Remote))
        assertNull(bannerButton(ProjectorAvailability.WakeFailed, AppTab.Remote))
    }

    @Test
    fun `off offers Power On - wake failed offers Try again - both call Power On - off the Remote tab`() {
        assertEquals(BannerButton("Power On", BannerButtonAction.PowerOn), bannerButton(ProjectorAvailability.Off, AppTab.Picture))
        assertEquals(BannerButton("Try again", BannerButtonAction.PowerOn), bannerButton(ProjectorAvailability.WakeFailed, AppTab.Advanced))
        assertEquals(BannerButton("Power On", BannerButtonAction.PowerOn), bannerButton(ProjectorAvailability.Off, AppTab.LensStatus))
    }

    @Test
    fun `no button while Unknown - On - No network or Waking - on any tab`() {
        for (tab in AppTab.entries) {
            assertNull(bannerButton(ProjectorAvailability.Unknown, tab))
            assertNull(bannerButton(ProjectorAvailability.On, tab))
            assertNull(bannerButton(ProjectorAvailability.NoNetwork, tab))
            assertNull(bannerButton(ProjectorAvailability.Waking, tab))
        }
    }

    @Test
    fun `the Power key pulses only for Off and WakeFailed`() {
        assertTrue(powerKeyPulses(ProjectorAvailability.Off))
        assertTrue(powerKeyPulses(ProjectorAvailability.WakeFailed))
        assertFalse(powerKeyPulses(ProjectorAvailability.Unknown))
        assertFalse(powerKeyPulses(ProjectorAvailability.On))
        assertFalse(powerKeyPulses(ProjectorAvailability.NoNetwork))
        assertFalse(powerKeyPulses(ProjectorAvailability.Waking))
    }

    @Test
    fun `code states are the warning tone and point at the code`() {
        assertEquals(
            BannerContent("Needs a security code", "Enter the code set in AWOL Link", warning = true),
            bannerContent(ProjectorAvailability.CodeNeeded),
        )
        assertEquals(
            BannerContent("Security code didn't work", "Enter the code set in AWOL Link", warning = true),
            bannerContent(ProjectorAvailability.CodeWrong),
        )
    }

    @Test
    fun `busy says so - with no button and no pulsing Power key`() {
        assertEquals(
            BannerContent("Projector is busy", "Another device is connected to it"),
            bannerContent(ProjectorAvailability.Busy),
        )
        for (tab in AppTab.entries) assertEquals(null, bannerButton(ProjectorAvailability.Busy, tab))
        assertFalse(powerKeyPulses(ProjectorAvailability.Busy))
    }

    @Test
    fun `code states offer Enter code on every tab`() {
        val expected = BannerButton("Enter code", BannerButtonAction.EnterCode)
        for (tab in AppTab.entries) {
            assertEquals(expected, bannerButton(ProjectorAvailability.CodeNeeded, tab))
            assertEquals(expected, bannerButton(ProjectorAvailability.CodeWrong, tab))
        }
    }

    @Test
    fun `the Power key doesn't pulse while a code is needed`() {
        assertFalse(powerKeyPulses(ProjectorAvailability.CodeNeeded))
        assertFalse(powerKeyPulses(ProjectorAvailability.CodeWrong))
    }

    @Test
    fun `the settings tab gets the banner's buttons like the other non-remote tabs`() {
        assertEquals(BannerButton("Power On", BannerButtonAction.PowerOn), bannerButton(ProjectorAvailability.Off, AppTab.Settings))
        assertEquals(BannerButton("Enter code", BannerButtonAction.EnterCode), bannerButton(ProjectorAvailability.CodeNeeded, AppTab.Settings))
    }
}
