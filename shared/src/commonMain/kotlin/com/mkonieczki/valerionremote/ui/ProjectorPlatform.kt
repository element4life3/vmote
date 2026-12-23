package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.ProjectorTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow

/**
 * What ConnectionViewModel needs from the phone it runs on: sockets, saved settings, the Wi-Fi
 * check, a clock and the app's version. Android: AndroidProjectorPlatform.
 */
interface ProjectorPlatform {
    val prefs: ProjectorPrefs

    /** A new TCP session holder whose listener runs in [scope]. */
    fun openTransport(scope: CoroutineScope): ProjectorTransport

    /** Everyone who answers the broadcast search within its window, or fewer if [stopWhen] ends it early. */
    suspend fun search(stopWhen: (List<DiscoveredProjector>) -> Boolean = { false }): List<DiscoveredProjector>

    /** Broadcasts a Wake-on-LAN magic packet for [mac] (normalized). */
    suspend fun sendWakeOnLan(mac: String)

    /** Whether the phone is on a local network (Wi-Fi or Ethernet); a missing permission may make it fail, which ConnectionViewModel reads as on a network. */
    val onLocalNetwork: Flow<Boolean>

    /**
     * Returns once the phone lets VMote onto the local network. Only Android 17 and up hold it back
     * (the ACCESS_LOCAL_NETWORK permission, asked for by LocalNetworkGate); everywhere else that's at once.
     */
    suspend fun awaitLocalNetworkAccess() {}

    /** A clock in ms that keeps counting while the phone sleeps; only differences mean anything. */
    fun elapsedRealtimeMs(): Long

    /** This install's version, or null if it can't be read (What's new then shows nothing). */
    fun appInstall(): AppInstall?
}

/**
 * [freshInstall]: installed and never updated, so everything is new. [ios]: the iPhone and iPad
 * app, whose [versionCode] is its build number and counts separately from Android's.
 */
data class AppInstall(val versionCode: Long, val freshInstall: Boolean, val ios: Boolean = false)
