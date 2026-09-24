package com.mkonieczki.valerionremote.net

import com.mkonieczki.valerionremote.net.PollOutcome.FAILED
import com.mkonieczki.valerionremote.net.PollOutcome.NONE
import com.mkonieczki.valerionremote.net.PollOutcome.SUCCEEDED
import com.mkonieczki.valerionremote.net.ProjectorAvailability.NoNetwork
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Off
import com.mkonieczki.valerionremote.net.ProjectorAvailability.On
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Unknown
import com.mkonieczki.valerionremote.net.ProjectorAvailability.WakeFailed
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Waking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectorAvailabilityTest {

    private fun availability(
        onLocalNetwork: Boolean = true,
        lastPoll: PollOutcome = NONE,
        power: String? = null,
        wake: WakePhase = WakePhase.IDLE,
    ) = projectorAvailability(onLocalNetwork, lastPoll, power, wake)

    @Test
    fun `Unknown before the first poll result`() {
        assertEquals(Unknown, availability())
    }

    @Test
    fun `one failed poll round is Off`() {
        assertEquals(Off, availability(lastPoll = FAILED))
    }

    @Test
    fun `a round that got through with no power reading yet is On`() {
        assertEquals(On, availability(lastPoll = SUCCEEDED))
    }

    @Test
    fun `answers and reports powered on is On`() {
        assertEquals(On, availability(lastPoll = SUCCEEDED, power = "1"))
    }

    @Test
    fun `answers but reports standby is Off`() {
        assertEquals(Off, availability(lastPoll = SUCCEEDED, power = "0"))
    }

    @Test
    fun `answers but reports off is Off`() {
        assertEquals(Off, availability(lastPoll = SUCCEEDED, power = "2"))
    }

    @Test
    fun `an unfamiliar power value while answering is On`() {
        // Only 0 and 2 are documented as not on; anything else (e.g. a warm-up code) must not
        // lock the keys.
        assertEquals(On, availability(lastPoll = SUCCEEDED, power = "3"))
    }

    @Test
    fun `a standby reading before any poll result is Off`() {
        assertEquals(Off, availability(power = "0"))
    }

    @Test
    fun `a powered-on reading before any poll result is On`() {
        assertEquals(On, availability(power = "1"))
    }

    @Test
    fun `a failed round wins over a still-fresh powered-on reading`() {
        assertEquals(Off, availability(lastPoll = FAILED, power = "1"))
    }

    @Test
    fun `no local network wins over everything`() {
        for (poll in PollOutcome.entries) for (power in listOf(null, "0", "1")) for (wake in WakePhase.entries) {
            assertEquals(NoNetwork, availability(onLocalNetwork = false, lastPoll = poll, power = power, wake = wake))
        }
    }

    @Test
    fun `Power On pressed is Waking whatever the last poll said`() {
        for (poll in PollOutcome.entries) for (power in listOf(null, "0", "1")) {
            assertEquals(Waking, availability(lastPoll = poll, power = power, wake = WakePhase.WAKING))
        }
    }

    @Test
    fun `wake window over with no answer is WakeFailed`() {
        assertEquals(WakeFailed, availability(lastPoll = FAILED, wake = WakePhase.FAILED))
        assertEquals(WakeFailed, availability(lastPoll = NONE, wake = WakePhase.FAILED))
    }

    @Test
    fun `WakeFailed while it answers but still reports standby`() {
        assertEquals(WakeFailed, availability(lastPoll = SUCCEEDED, power = "0", wake = WakePhase.FAILED))
    }

    @Test
    fun `answering and powered on clears WakeFailed`() {
        // e.g. the user turned it on with its own remote after the wake failed.
        assertEquals(On, availability(lastPoll = SUCCEEDED, power = "1", wake = WakePhase.FAILED))
        assertEquals(On, availability(lastPoll = SUCCEEDED, wake = WakePhase.FAILED))
    }

    @Test
    fun `presses are held back only while the projector is known to be unavailable`() {
        assertFalse(Unknown.blocksPresses)
        assertFalse(On.blocksPresses)
        assertTrue(Off.blocksPresses)
        assertTrue(NoNetwork.blocksPresses)
        assertTrue(Waking.blocksPresses)
        assertTrue(WakeFailed.blocksPresses)
    }
}
