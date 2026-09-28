package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.delay
import java.io.IOException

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
 * stop for the user to pick among several, otherwise wait [intervalMs] and go again.
 *
 * No round starts past [windowMs] (measured on [now], like [retryOnIoError]) — except the send
 * right after a switch: the projector just answered there, so it's awake. Security code
 * exceptions from [trySend] propagate (retrying can't fix them). A failing [search] counts as
 * nothing found. [stillOurs] false, or no address, ends it as [WakeRoundsResult.Abandoned]
 * before anything else is sent or switched.
 */
suspend fun wakeRounds(
    windowMs: Long,
    intervalMs: Long,
    now: () -> Long = System::currentTimeMillis,
    currentAddress: () -> String?,
    stillOurs: () -> Boolean,
    trySend: suspend () -> Unit,
    search: suspend () -> List<DiscoveredProjector>,
    switchTo: suspend (String) -> Boolean,
): WakeRoundsResult {
    val start = now()
    while (true) {
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        val current = currentAddress() ?: return WakeRoundsResult.Abandoned
        try {
            trySend()
            return WakeRoundsResult.Sent
        } catch (e: IOException) {
            if (e is ProjectorSecurityCodeNeededException || e is ProjectorSecurityCodeWrongException) throw e
        }
        val results = try {
            search()
        } catch (e: IOException) {
            emptyList()
        }
        if (!stillOurs()) return WakeRoundsResult.Abandoned
        when (val recovery = recoveryFor(current, results)) {
            is Recovery.Reconnect -> if (switchTo(recovery.ipAddress)) continue
            is Recovery.Choose -> return WakeRoundsResult.Choose(recovery.projectors)
            Recovery.GiveUp -> Unit
        }
        if (now() - start + intervalMs > windowMs) return WakeRoundsResult.NoAnswer
        delay(intervalMs)
    }
}
