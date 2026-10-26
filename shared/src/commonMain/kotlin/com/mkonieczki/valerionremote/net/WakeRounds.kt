package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.delay
import kotlinx.io.IOException

/**
 * How long after Power On the saved address gets to answer before [wakeRounds] will switch to, or
 * offer a choice of, projectors elsewhere. A short standby's wake has it answering in ~2 s; a
 * second projector already on in the house must not be taken for the user's while theirs is
 * still coming up.
 */
const val WAKE_SWITCH_GRACE_MS = 6_000L

/** How [wakeRounds] ended. */
sealed class WakeRoundsResult {
    /** Power On got through. */
    data object Sent : WakeRoundsResult()

    /** The window ran out without it getting through anywhere. */
    data object NoAnswer : WakeRoundsResult()

    /** Several projectors answered and none at the address in use: which one is the user's call. */
    data class Choose(val projectors: List<DiscoveredProjector>) : WakeRoundsResult()

    /** The user disconnected, connected elsewhere or pressed Power again: not this wake's call now. */
    data object Abandoned : WakeRoundsResult()
}

/**
 * Power On after the Wake-on-LAN packet. The packet finds the projector by MAC wherever it is,
 * but its address may have changed during a long standby (observed: .69 went to another device
 * and the projector came back at .79), so sending only to the saved address wasted the whole
 * window. Each round: [trySend] to [currentAddress]; if that fails, [search] once and follow
 * [recoveryFor] — [switchTo] a single projector found elsewhere and send there straight away,
 * stop for the user to pick among several, otherwise wait [intervalMs] and go again (at once if
 * the search heard the saved address). Neither switching nor the choice happens before
 * [switchGraceMs]: until then the saved address may simply not be up yet.
 *
 * No round starts past [windowMs] (measured on [now], like [retryOnIoError]) — except the send
 * right after a switch, once: the projector just answered there, so it's awake. A search whose
 * address changed meanwhile (another recovery moved the connection) is not acted on. Security code
 * exceptions from [trySend] propagate (retrying can't fix them), and so does ProjectorBusyException
 * (it's awake right here). A failing [search] counts as nothing found. [stillOurs] false, or no
 * address, ends it as [WakeRoundsResult.Abandoned] before anything else is sent or switched.
 */
suspend fun wakeRounds(
    windowMs: Long,
    intervalMs: Long,
    switchGraceMs: Long,
    now: () -> Long = ::monotonicMillis,
    currentAddress: () -> String?,
    stillOurs: () -> Boolean,
    trySend: suspend () -> Unit,
    search: suspend (savedAddress: String) -> List<DiscoveredProjector>,
    switchTo: suspend (String) -> Boolean,
): WakeRoundsResult {
    val start = now()
    // Past the window, one switch still gets its send (it just answered there); a second doesn't.
    var switchedPastWindow = false
    while (true) {
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        val current = currentAddress() ?: return WakeRoundsResult.Abandoned
        try {
            trySend()
            return WakeRoundsResult.Sent
        } catch (e: IOException) {
            if (e is ProjectorSecurityCodeNeededException || e is ProjectorSecurityCodeWrongException) throw e
            // It let us in, so it's awake here: searching can't help, and switching would be wrong.
            if (e is ProjectorBusyException) throw e
        }
        val results = try {
            search(current)
        } catch (e: IOException) {
            emptyList()
        }
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        // A key press's recovery moved the connection during the search, which was about the old
        // address: act on nothing it found, and send to the new address straight away.
        if (currentAddress() != current) continue
        // Inside the grace period only the saved address counts: anything else may be another
        // projector in the house, answering while the user's is still coming up.
        val mayLookElsewhere = now() - start >= switchGraceMs
        when (val recovery = recoveryFor(current, results)) {
            is Recovery.Reconnect -> if (mayLookElsewhere) {
                val pastWindow = now() - start > windowMs
                if (pastWindow && switchedPastWindow) return WakeRoundsResult.NoAnswer
                if (switchTo(recovery.ipAddress)) {
                    if (pastWindow) switchedPastWindow = true
                    continue
                }
            }
            is Recovery.Choose -> if (mayLookElsewhere) return WakeRoundsResult.Choose(recovery.projectors)
            Recovery.GiveUp -> Unit
        }
        // It answered at the saved address: it's awake there, so no waiting before the next send.
        val wait = if (results.any { it.ipAddress == current }) 0L else intervalMs
        // A switch refused because the user acted: theirs to decide, not "no answer".
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        if (now() - start + wait > windowMs) return WakeRoundsResult.NoAnswer
        if (wait > 0) delay(wait)
    }
}
