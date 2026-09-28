package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.DiscoveredProjector
import org.junit.Assert.assertEquals
import org.junit.Test

class RootScreenTest {

    @Test
    fun `while the saved address is still being read, nothing but the background shows`() {
        // Showing the Find screen until then flashed it on every relaunch.
        assertEquals(RootScreen.Blank, rootScreen(ConnectionUiState.Starting))
    }

    @Test
    fun `connected shows the tabs`() {
        assertEquals(RootScreen.Tabs, rootScreen(ConnectionUiState.Connected("192.168.1.20")))
    }

    @Test
    fun `every other state shows the Find screen`() {
        val found = listOf(DiscoveredProjector("192.168.1.20", "%2ACKN=Projector"))
        for (state in listOf(
            ConnectionUiState.Disconnected,
            ConnectionUiState.Searching,
            ConnectionUiState.Found(found),
            ConnectionUiState.NothingFound,
        )) {
            assertEquals("for $state", RootScreen.Discovery, rootScreen(state))
        }
    }
}
