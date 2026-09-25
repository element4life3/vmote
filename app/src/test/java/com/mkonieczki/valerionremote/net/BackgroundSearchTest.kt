package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Amendment 2: when nothing answers, look for a projector that moved before calling it Off.
class BackgroundSearchTest {

    private val now = 100_000L

    private fun action(
        waking: Boolean = false,
        searching: Boolean = false,
        lastSearchAtMs: Long? = null,
    ) = unansweredRoundAction(waking, searching, lastSearchAtMs, now)

    @Test
    fun `the first time nothing answers, search before deciding Off`() {
        assertEquals(UnansweredRoundAction.SEARCH_FIRST, action(lastSearchAtMs = null))
    }

    @Test
    fun `within 30 s of the last search, Off without a new search`() {
        assertEquals(UnansweredRoundAction.OFF, action(lastSearchAtMs = now - BACKGROUND_SEARCH_INTERVAL_MS + 1))
    }

    @Test
    fun `while it stays unreachable, search again every 30 s`() {
        assertEquals(UnansweredRoundAction.SEARCH_FIRST, action(lastSearchAtMs = now - BACKGROUND_SEARCH_INTERVAL_MS))
        assertEquals(30_000L, BACKGROUND_SEARCH_INTERVAL_MS)
    }

    @Test
    fun `never while Waking - Power On's own flow recovers the address`() {
        assertEquals(UnansweredRoundAction.OFF, action(waking = true, lastSearchAtMs = null))
        assertEquals(UnansweredRoundAction.OFF, action(waking = true, searching = true))
    }

    @Test
    fun `one search at a time - a round during a search leaves the decision to it`() {
        // Keeps the previous state rather than flashing Off while the search runs.
        assertEquals(UnansweredRoundAction.AWAIT_SEARCH, action(searching = true, lastSearchAtMs = null))
        assertEquals(UnansweredRoundAction.AWAIT_SEARCH, action(searching = true, lastSearchAtMs = now - 1))
    }

    private val home = DiscoveredProjector("192.168.68.78", "%2ACKN=VisionMaster Max")
    private val moved = DiscoveredProjector("192.168.68.69", "%2ACKN=VisionMaster Max")
    private val other = DiscoveredProjector("192.168.68.70", "%2ACKN=Living Room Projector")

    @Test
    fun `a single projector at a new address is reconnected to silently`() {
        assertEquals("192.168.68.69", backgroundReconnectAddress("192.168.68.78", listOf(moved)))
    }

    @Test
    fun `nothing found stays Off`() {
        assertNull(backgroundReconnectAddress("192.168.68.78", emptyList()))
    }

    @Test
    fun `found at the same address stays Off`() {
        assertNull(backgroundReconnectAddress("192.168.68.78", listOf(home)))
        assertNull(backgroundReconnectAddress("192.168.68.78", listOf(home, other)))
    }

    @Test
    fun `several projectors and none at the old address stays Off - no chooser from a background check`() {
        assertNull(backgroundReconnectAddress("192.168.68.78", listOf(moved, other)))
    }
}
