package com.mkonieczki.valerionremote.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether the phone has a Wi-Fi or Ethernet network up — the only kind the projector can be on.
 * Needs ACCESS_NETWORK_STATE.
 */
class LocalNetworkMonitor(context: Context) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    val onLocalNetwork: Flow<Boolean> = callbackFlow {
        // Read before registering, so the callback's reports can only follow it, never be
        // overwritten by it.
        val tracker = LocalNetworkTracker<Network>(initial = activeNetworkIsLocal())
        trySend(tracker.isOnLocalNetwork)

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(tracker.available(network))
            }

            override fun onLost(network: Network) {
                trySend(tracker.lost(network))
            }
        }
        // The default request asks for internet access; a home network whose internet is down
        // (or a projector on its own router) still reaches the projector, so drop that.
        val request = NetworkRequest.Builder()
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        connectivity.registerNetworkCallback(request, callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun activeNetworkIsLocal(): Boolean {
        val capabilities = connectivity.activeNetwork?.let { connectivity.getNetworkCapabilities(it) }
            ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
