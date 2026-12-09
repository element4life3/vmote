package com.mkonieczki.valerionremote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkAccessTest {
    @Test
    fun `only Android 17 and up ask, and only an app that targets it`() {
        assertTrue(LocalNetworkAccess.asked(deviceSdk = 37, targetSdk = 37))
        assertTrue(LocalNetworkAccess.asked(deviceSdk = 38, targetSdk = 37))
        assertFalse(LocalNetworkAccess.asked(deviceSdk = 36, targetSdk = 37))
        assertFalse(LocalNetworkAccess.asked(deviceSdk = 26, targetSdk = 37))
        assertFalse(LocalNetworkAccess.asked(deviceSdk = 37, targetSdk = 36))
    }

    @Test
    fun `the main key asks, asks again, then sends the user to Settings`() {
        assertEquals(GateStep.Ask, gateStep(refused = false, canAskAgain = true))
        assertEquals(GateStep.AskAgain, gateStep(refused = true, canAskAgain = true))
        assertEquals(GateStep.OpenSettings, gateStep(refused = true, canAskAgain = false))
    }
}
