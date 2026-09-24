package com.mkonieczki.valerionremote.net

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalNetworkTrackerTest {

    @Test
    fun `starts from the initial answer`() {
        assertEquals(true, LocalNetworkTracker<String>(initial = true).isOnLocalNetwork)
        assertEquals(false, LocalNetworkTracker<String>(initial = false).isOnLocalNetwork)
    }

    @Test
    fun `a local network appearing means on the local network`() {
        val tracker = LocalNetworkTracker<String>(initial = false)
        assertEquals(true, tracker.available("wifi"))
    }

    @Test
    fun `stays on while any local network remains`() {
        val tracker = LocalNetworkTracker<String>(initial = false)
        tracker.available("wifi")
        tracker.available("ethernet")
        assertEquals(true, tracker.lost("wifi"))
        assertEquals(false, tracker.lost("ethernet"))
    }

    @Test
    fun `losing a network it never saw leaves the initial answer alone`() {
        // The initial answer came from the active network before the callback registered; the
        // callback reports that same network as available right after.
        val tracker = LocalNetworkTracker<String>(initial = true)
        assertEquals(true, tracker.lost("cellular"))
    }

    @Test
    fun `once the callback has spoken, an empty set is off`() {
        val tracker = LocalNetworkTracker<String>(initial = true)
        tracker.available("wifi")
        assertEquals(false, tracker.lost("wifi"))
    }
}
