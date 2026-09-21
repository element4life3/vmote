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
