package com.mkonieczki.valerionremote.net

/**
 * Whether any local (Wi-Fi/Ethernet) network is up, from a network callback's available/lost
 * reports. [initial] is the answer read before the callback was registered; it stands until the
 * callback first reports a network, since the callback only ever speaks about networks it saw.
 * Not thread-safe: feed it from one thread (the callback's).
 */
class LocalNetworkTracker<N>(private val initial: Boolean) {
    private val networks = mutableSetOf<N>()
    private var heardFromCallback = false

    val isOnLocalNetwork: Boolean
        get() = if (heardFromCallback) networks.isNotEmpty() else initial

    fun available(network: N): Boolean {
        heardFromCallback = true
        networks += network
        return isOnLocalNetwork
    }

    fun lost(network: N): Boolean {
        if (networks.remove(network)) heardFromCallback = true
        return isOnLocalNetwork
    }
}
