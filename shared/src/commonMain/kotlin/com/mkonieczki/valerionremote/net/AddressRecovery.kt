package com.mkonieczki.valerionremote.net

/** What to do about the connected address after a command failed and a search was run. */
sealed class Recovery {
    /** The projector moved: reconnect to this address. */
    data class Reconnect(val ipAddress: String) : Recovery()

    /** Several candidates and none is the current address: let the user pick. */
    data class Choose(val projectors: List<DiscoveredProjector>) : Recovery()

    /** Nothing to do — the address is still right, or nothing answered at all. */
    data object GiveUp : Recovery()
}

// The projector's DHCP lease can change while it sits in standby (observed: .77 -> .68 over a
// weekend), leaving every command going nowhere while the app still says "Connected". Only act
// when the search is unambiguous: a search that still answers from the current address means
// the address is fine and the command failed for some other reason.
fun recoveryFor(currentIpAddress: String, searchResults: List<DiscoveredProjector>): Recovery = when {
    searchResults.isEmpty() -> Recovery.GiveUp
    searchResults.any { it.ipAddress == currentIpAddress } -> Recovery.GiveUp
    searchResults.size == 1 -> Recovery.Reconnect(searchResults.first().ipAddress)
    else -> Recovery.Choose(searchResults)
}


// Background search (design.md, Amendment 2): a DHCP move leaves nothing answering at the saved
// address while the projector is on, and the banner blocks the key presses that used to trigger
// a search. So a poll round that would make the state Off because nothing answered looks first.

/** While nothing answers, how often to look again for a projector that moved or came back. */
const val BACKGROUND_SEARCH_INTERVAL_MS = 30_000L

/** What to do about a poll round that nothing answered (its verdict was FAILED). */
enum class UnansweredRoundAction {
    /** Run a quiet discovery search first; it decides between reconnecting and Off. */
    SEARCH_FIRST,
    /** A search is already running: leave the decision (and the state shown) to it. */
    AWAIT_SEARCH,
    /** Off now, without searching. */
    OFF,
}

/**
 * [UnansweredRoundAction] for a round nothing answered. Never a search while Power On is waking
 * it (its own flow recovers the address), one search at a time, and no more than every
 * [BACKGROUND_SEARCH_INTERVAL_MS] since the last one finished ([lastSearchAtMs] null: none since
 * the projector last answered).
 */
fun unansweredRoundAction(
    waking: Boolean,
    searching: Boolean,
    lastSearchAtMs: Long?,
    nowMs: Long,
    intervalMs: Long = BACKGROUND_SEARCH_INTERVAL_MS,
): UnansweredRoundAction = when {
    waking -> UnansweredRoundAction.OFF
    searching -> UnansweredRoundAction.AWAIT_SEARCH
    lastSearchAtMs == null || nowMs - lastSearchAtMs >= intervalMs -> UnansweredRoundAction.SEARCH_FIRST
    else -> UnansweredRoundAction.OFF
}

/**
 * The address to reconnect to silently after a background search, or null to leave it (and
 * call it Off). Only [recoveryFor]'s unambiguous Reconnect: a background check never pops the
 * chooser, which is left to a key press.
 */
fun backgroundReconnectAddress(currentIpAddress: String, searchResults: List<DiscoveredProjector>): String? =
    (recoveryFor(currentIpAddress, searchResults) as? Recovery.Reconnect)?.ipAddress
