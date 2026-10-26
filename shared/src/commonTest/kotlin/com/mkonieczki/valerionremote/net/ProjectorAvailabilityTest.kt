package com.mkonieczki.valerionremote.net

import com.mkonieczki.valerionremote.net.PollOutcome.FAILED
import com.mkonieczki.valerionremote.net.PollOutcome.NONE
import com.mkonieczki.valerionremote.net.PollOutcome.SUCCEEDED
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Busy
import com.mkonieczki.valerionremote.net.ProjectorAvailability.CodeNeeded
import com.mkonieczki.valerionremote.net.ProjectorAvailability.CodeWrong
import com.mkonieczki.valerionremote.net.ProjectorAvailability.NoNetwork
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Off
import com.mkonieczki.valerionremote.net.ProjectorAvailability.On
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Unknown
import com.mkonieczki.valerionremote.net.ProjectorAvailability.WakeFailed
import com.mkonieczki.valerionremote.net.ProjectorAvailability.Waking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProjectorAvailabilityTest {

    private val pressedAt = 100_000L

    private fun waking(elapsedMs: Long = 0) = Wake(WakeStatus.WAKING, pressedAt) to pressedAt + elapsedMs

    private fun availability(
        onLocalNetwork: Boolean = true,
        lastPoll: PollOutcome = NONE,
        power: String? = null,
        wake: Wake? = null,
        nowMs: Long = pressedAt,
        code: CodeProblem? = null,
        busy: Boolean = false,
    ) = projectorAvailability(onLocalNetwork, lastPoll, power, wake, nowMs, code, busy)

    private fun availabilityWaking(elapsedMs: Long, lastPoll: PollOutcome = NONE, power: String? = null): ProjectorAvailability {
        val (wake, now) = waking(elapsedMs)
        return availability(lastPoll = lastPoll, power = power, wake = wake, nowMs = now)
    }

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
        val wakes = listOf(null) + WakeStatus.entries.map { Wake(it, pressedAt) }
        for (poll in PollOutcome.entries) for (power in listOf(null, "0", "1")) for (wake in wakes) {
            assertEquals(NoNetwork, availability(onLocalNetwork = false, lastPoll = poll, power = power, wake = wake))
        }
    }

    @Test
    fun `Power On pressed is Waking whatever the last poll said`() {
        for (poll in PollOutcome.entries) {
            assertEquals(Waking, availabilityWaking(elapsedMs = 0, lastPoll = poll))
        }
    }

    @Test
    fun `standby replies while waking stay Waking`() {
        // Warming up, or only the network woke: POWR=0 is expected for a while.
        assertEquals(Waking, availabilityWaking(elapsedMs = 5_000, lastPoll = SUCCEEDED, power = "0"))
        assertEquals(Waking, availabilityWaking(elapsedMs = 5_000, lastPoll = SUCCEEDED, power = "2"))
    }

    @Test
    fun `replies without a power reading don't end Waking`() {
        assertEquals(Waking, availabilityWaking(elapsedMs = 5_000, lastPoll = SUCCEEDED))
    }

    @Test
    fun `an unfamiliar power value doesn't end Waking`() {
        assertEquals(Waking, availabilityWaking(elapsedMs = 5_000, lastPoll = SUCCEEDED, power = "3"))
    }

    @Test
    fun `power reading of 1 while waking is On`() {
        assertEquals(On, availabilityWaking(elapsedMs = 8_000, lastPoll = SUCCEEDED, power = "1"))
    }

    @Test
    fun `waking holds right up to the display window`() {
        assertEquals(Waking, availabilityWaking(elapsedMs = WAKE_DISPLAY_WINDOW_MS - 1, lastPoll = FAILED))
    }

    @Test
    fun `no power-on by the end of the display window is WakeFailed`() {
        assertEquals(WakeFailed, availabilityWaking(elapsedMs = WAKE_DISPLAY_WINDOW_MS, lastPoll = FAILED))
        assertEquals(WakeFailed, availabilityWaking(elapsedMs = WAKE_DISPLAY_WINDOW_MS, lastPoll = SUCCEEDED, power = "0"))
    }

    @Test
    fun `the display window is 30 seconds`() {
        assertEquals(30_000L, WAKE_DISPLAY_WINDOW_MS)
    }

    private val windowOver = pressedAt + WAKE_DISPLAY_WINDOW_MS

    @Test
    fun `sends that never got out still show Waking until the display window ends`() {
        // A slow projector may still wake (and report POWR=1) after Power On gave up sending.
        val noAnswer = Wake(WakeStatus.NO_ANSWER, pressedAt)
        assertEquals(Waking, availability(lastPoll = FAILED, wake = noAnswer, nowMs = pressedAt + 18_000))
        assertEquals(Waking, availability(lastPoll = FAILED, wake = noAnswer, nowMs = windowOver - 1))
    }

    @Test
    fun `power reading of 1 after the sends failed but inside the window is On`() {
        assertEquals(On, availability(lastPoll = SUCCEEDED, power = "1", wake = Wake(WakeStatus.NO_ANSWER, pressedAt), nowMs = pressedAt + 20_000))
    }

    @Test
    fun `sends that never got out are WakeFailed once the window ends`() {
        assertEquals(WakeFailed, availability(lastPoll = FAILED, wake = Wake(WakeStatus.NO_ANSWER, pressedAt), nowMs = windowOver))
        assertEquals(WakeFailed, availability(lastPoll = NONE, wake = Wake(WakeStatus.NO_ANSWER, pressedAt), nowMs = windowOver))
    }

    @Test
    fun `a failed wake stays while it answers but reports standby`() {
        assertEquals(WakeFailed, availability(lastPoll = SUCCEEDED, power = "0", wake = Wake(WakeStatus.NO_ANSWER, pressedAt), nowMs = windowOver))
    }

    @Test
    fun `answering and powered on clears a failed wake`() {
        // e.g. the user turned it on with its own remote after the wake failed.
        for (status in WakeStatus.entries) {
            assertEquals(On, availability(lastPoll = SUCCEEDED, power = "1", wake = Wake(status, pressedAt), nowMs = windowOver + 60_000))
        }
    }

    @Test
    fun `a wake counts as in progress only inside the display window`() {
        assertEquals(false, wakeInProgress(null, pressedAt))
        for (status in WakeStatus.entries) {
            assertEquals(true, wakeInProgress(Wake(status, pressedAt), pressedAt))
            assertEquals(true, wakeInProgress(Wake(status, pressedAt), windowOver - 1))
            // A write that went through but never produced POWR=1 must not block the
            // background search forever.
            assertEquals(false, wakeInProgress(Wake(status, pressedAt), windowOver))
        }
    }

    @Test
    fun `Power On retries for longer than the old 15 s`() {
        assertTrue(POWER_ON_RETRY_WINDOW_MS > 15_000L)
    }

    @Test
    fun `while Power On is still sending it stays Waking past the display window`() {
        // Its last retry, the address search and a send queued behind polls can run past 30 s;
        // "Couldn't wake projector" then flipping to On is exactly what must not happen.
        for (status in WakeStatus.entries) {
            val sending = Wake(status, pressedAt, inFlight = true)
            assertEquals(Waking, availability(lastPoll = FAILED, wake = sending, nowMs = windowOver + 8_000))
            assertEquals(true, wakeInProgress(sending, windowOver + 8_000))
        }
    }

    @Test
    fun `power reading of 1 while Power On is still sending is On`() {
        val sending = Wake(WakeStatus.WAKING, pressedAt, inFlight = true)
        assertEquals(On, availability(lastPoll = SUCCEEDED, power = "1", wake = sending, nowMs = pressedAt + 5_000))
        assertEquals(On, availability(lastPoll = SUCCEEDED, power = "1", wake = sending, nowMs = windowOver + 5_000))
    }

    @Test
    fun `failed only once the sending has finished and the window has passed`() {
        val done = Wake(WakeStatus.NO_ANSWER, pressedAt, inFlight = false)
        assertEquals(Waking, availability(lastPoll = FAILED, wake = done, nowMs = windowOver - 1))
        assertEquals(WakeFailed, availability(lastPoll = FAILED, wake = done, nowMs = windowOver))
    }

    @Test
    fun `presses are held back only while the projector is known to be unavailable`() {
        assertFalse(Unknown.blocksPresses)
        assertFalse(On.blocksPresses)
        assertTrue(Off.blocksPresses)
        assertTrue(NoNetwork.blocksPresses)
        assertTrue(Waking.blocksPresses)
        assertTrue(WakeFailed.blocksPresses)
        assertTrue(CodeNeeded.blocksPresses)
        assertTrue(CodeWrong.blocksPresses)
        assertTrue(Busy.blocksPresses)
    }

    @Test
    fun `a security code problem wins over everything but no network`() {
        assertEquals(CodeNeeded, availability(lastPoll = FAILED, code = CodeProblem.NEEDED))
        assertEquals(CodeWrong, availability(lastPoll = FAILED, code = CodeProblem.WRONG))
        assertEquals(CodeNeeded, availability(lastPoll = SUCCEEDED, power = "1", code = CodeProblem.NEEDED))
        val (wake, now) = waking()
        assertEquals(CodeNeeded, availability(wake = wake, nowMs = now, code = CodeProblem.NEEDED))
        assertEquals(NoNetwork, availability(onLocalNetwork = false, code = CodeProblem.NEEDED))
    }

    @Test
    fun `busy wins over off - waking - a failed wake and an old power reading`() {
        // Another device holds the projector's one session: it's there, just not answering us.
        assertEquals(Busy, availability(lastPoll = FAILED, busy = true))
        assertEquals(Busy, availability(lastPoll = SUCCEEDED, power = "1", busy = true))
        val (wake, now) = waking()
        assertEquals(Busy, availability(wake = wake, nowMs = now, busy = true))
        val (failedWake, later) = waking(WAKE_DISPLAY_WINDOW_MS + 1)
        assertEquals(Busy, availability(lastPoll = FAILED, wake = failedWake, nowMs = later, busy = true))
    }

    @Test
    fun `no network and a code problem win over busy`() {
        assertEquals(NoNetwork, availability(onLocalNetwork = false, busy = true))
        assertEquals(CodeNeeded, availability(code = CodeProblem.NEEDED, busy = true))
    }

    // --- Poll rounds are decided by replies, not by writes ---

    private fun verdict(
        wroteAtMs: Long? = 1_000L,
        freshSession: Boolean = false,
        lastReplyAtMs: Long? = null,
        nowMs: Long = 1_000L + REPLY_TIMEOUT_MS,
    ) = pollRoundVerdict(wroteAtMs, freshSession, lastReplyAtMs, nowMs)

    @Test
    fun `a round whose send failed is FAILED at once`() {
        // Includes a reconnect that failed: that fails within the connect timeout.
        assertEquals(RoundVerdict.FAILED, verdict(wroteAtMs = null, lastReplyAtMs = 900L, nowMs = 1_000L))
    }

    @Test
    fun `a reply at or after the round's write is SUCCEEDED`() {
        assertEquals(RoundVerdict.SUCCEEDED, verdict(lastReplyAtMs = 1_000L, nowMs = 1_010L))
        assertEquals(RoundVerdict.SUCCEEDED, verdict(lastReplyAtMs = 1_050L, nowMs = 1_060L))
    }

    @Test
    fun `no reply yet within the reply timeout is undecided`() {
        assertEquals(null, verdict(nowMs = 1_000L + REPLY_TIMEOUT_MS - 1))
        assertEquals(null, verdict(freshSession = true, nowMs = 1_000L + REPLY_TIMEOUT_MS - 1))
    }

    @Test
    fun `a late reply after the timeout still counts once it has arrived`() {
        // Slow but alive (e.g. negotiating HDMI): the reply came after 3 s, before the decision.
        assertEquals(RoundVerdict.SUCCEEDED, verdict(lastReplyAtMs = 1_000L + REPLY_TIMEOUT_MS + 500, nowMs = 1_000L + REPLY_TIMEOUT_MS + 600))
    }

    @Test
    fun `the first unanswered round on a reused session only reconnects`() {
        // Maybe dead (no FIN/RST: writes land in the kernel buffer), maybe just slow; the next
        // round's reconnect decides. The last reply is from an earlier round.
        assertEquals(RoundVerdict.RECONNECT, verdict(freshSession = false, lastReplyAtMs = 1_000L - 3_000L))
        assertEquals(RoundVerdict.RECONNECT, verdict(freshSession = false, lastReplyAtMs = null))
    }

    @Test
    fun `reconnect succeeds - the fresh session is not Off before its replies are due`() {
        assertEquals(null, verdict(freshSession = true, nowMs = 1_000L + 100))
        assertEquals(RoundVerdict.SUCCEEDED, verdict(freshSession = true, lastReplyAtMs = 1_020L, nowMs = 1_030L))
    }

    @Test
    fun `reconnect fails - Off`() {
        assertEquals(RoundVerdict.FAILED, verdict(wroteAtMs = null, freshSession = false))
    }

    @Test
    fun `connects but never answers - FAILED after the fresh session's round goes unanswered`() {
        // The greeting says something is there, but a projector that never answers commands
        // must still end up Off: a greeting alone is "not failed", never SUCCEEDED.
        assertEquals(RoundVerdict.FAILED, verdict(freshSession = true, lastReplyAtMs = 1_000L - 3_000L))
    }

    @Test
    fun `dead session - Off even after the standby reading has aged out`() {
        // Before the fix: SUCCEEDED (from writes) + no power reading read as On.
        assertEquals(Off, availability(lastPoll = FAILED, power = null))
    }

    @Test
    fun `resume - the kept standby reading stays Off until the new round decides`() {
        // POWR survives the pre-round prune (see pruneStale keep), so a SUCCEEDED from before
        // the pause plus that reading is still Off, not a flash of On.
        assertEquals(Off, availability(lastPoll = SUCCEEDED, power = "0"))
    }

    @Test
    fun `after a send - the code problem is whatever that send found - from any previous one`() {
        for (previous in listOf(null, CodeProblem.NEEDED, CodeProblem.WRONG)) {
            val why = "previous $previous"
            assertEquals(null, codeProblemAfterSend(previous, SendOutcome.GOT_THROUGH), why)
            assertEquals(CodeProblem.NEEDED, codeProblemAfterSend(previous, SendOutcome.CODE_NEEDED), why)
            assertEquals(CodeProblem.WRONG, codeProblemAfterSend(previous, SendOutcome.CODE_WRONG), why)
            // Nothing answered, so nothing is asking for a code: a projector that left the
            // network mustn't stay CodeNeeded/CodeWrong (that locked Power On out).
            assertEquals(null, codeProblemAfterSend(previous, SendOutcome.NOTHING_ANSWERED), why)
            // Busy: it never got as far as asking, so it isn't asking for a code either.
            assertEquals(null, codeProblemAfterSend(previous, SendOutcome.BUSY), why)
        }
    }
}
