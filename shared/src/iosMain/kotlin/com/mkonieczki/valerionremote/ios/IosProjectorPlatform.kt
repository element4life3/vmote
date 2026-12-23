@file:OptIn(ExperimentalForeignApi::class)

package com.mkonieczki.valerionremote.ios

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.ProjectorTransport
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.monotonicMillis
import com.mkonieczki.valerionremote.ui.AppInstall
import com.mkonieczki.valerionremote.ui.ProjectorPlatform
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import okio.Path.Companion.toPath
import platform.Foundation.NSBundle
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Network.nw_interface_type_wifi
import platform.Network.nw_interface_type_wired
import platform.Network.nw_path_get_status
import platform.Network.nw_path_monitor_cancel
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.Network.nw_path_uses_interface_type
import platform.darwin.dispatch_get_main_queue
import platform.posix.CLOCK_MONOTONIC
import platform.posix.clock_gettime_nsec_np

private const val BROADCAST_ADDRESS = "255.255.255.255"
private const val SEARCH_TIMEOUT_MS = 3000L
private const val PROBE_INTERVAL_MS = 1000L
private const val SOCKET_POLL_TIMEOUT_MS = 300

/** ConnectionViewModel's iPhone parts (see ProjectorPlatform). */
class IosProjectorPlatform : ProjectorPlatform {
    override val prefs = ProjectorPrefs(prefsStore)

    override fun openTransport(scope: CoroutineScope): ProjectorTransport = IosProjectorConnection(scope)

    // Android's ProjectorDiscovery.search, on a BSD socket.
    override suspend fun search(stopWhen: (List<DiscoveredProjector>) -> Boolean): List<DiscoveredProjector> =
        withContext(Dispatchers.IO) {
            val found = mutableListOf<DiscoveredProjector>()
            val socket = try {
                UdpSocket(SOCKET_POLL_TIMEOUT_MS)
            } catch (e: IOException) {
                return@withContext found
            }
            try {
                val probe = AwolCommands.SEARCH.code.encodeToByteArray()
                val deadline = monotonicMillis() + SEARCH_TIMEOUT_MS
                var nextProbeAt = 0L
                while (isActive && monotonicMillis() < deadline) {
                    val now = monotonicMillis()
                    if (now >= nextProbeAt) {
                        try {
                            socket.send(probe, BROADCAST_ADDRESS, AwolCommands.PORT)
                        } catch (e: IOException) {
                            break
                        }
                        nextProbeAt = now + PROBE_INTERVAL_MS
                    }
                    val (ip, bytes) = try {
                        socket.receive() ?: continue
                    } catch (e: IOException) {
                        break
                    }
                    if (found.none { it.ipAddress == ip }) {
                        found.add(DiscoveredProjector(ip, bytes.decodeToString()))
                        if (stopWhen(found)) break
                    }
                }
            } finally {
                socket.close()
            }
            found
        }

    override suspend fun sendWakeOnLan(mac: String) = withContext(Dispatchers.IO) {
        val socket = UdpSocket(SOCKET_POLL_TIMEOUT_MS)
        try {
            socket.send(WakeOnLan.magicPacket(mac), BROADCAST_ADDRESS, WakeOnLan.PORT)
        } finally {
            socket.close()
        }
    }

    // Wi-Fi or wired up: the only networks the projector can be on (like LocalNetworkMonitor).
    override val onLocalNetwork: Flow<Boolean> = callbackFlow {
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path ->
            val local = nw_path_get_status(path) == nw_path_status_satisfied &&
                (nw_path_uses_interface_type(path, nw_interface_type_wifi) ||
                    nw_path_uses_interface_type(path, nw_interface_type_wired))
            trySend(local)
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
        awaitClose { nw_path_monitor_cancel(monitor) }
    }.distinctUntilChanged()

    // Darwin's CLOCK_MONOTONIC keeps counting while the phone sleeps, like elapsedRealtime().
    override fun elapsedRealtimeMs(): Long = (clock_gettime_nsec_np(CLOCK_MONOTONIC.toUInt()) / 1_000_000u).toLong()

    override fun appInstall(): AppInstall? {
        val version = (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleVersion") as? String)
            ?.toLongOrNull() ?: return null
        // iOS has no first-install time, so VMote notes its first launch itself.
        val defaults = NSUserDefaults.standardUserDefaults
        val fresh = defaults.objectForKey(FIRST_SEEN_KEY) == null
        if (fresh) defaults.setObject(version.toString(), FIRST_SEEN_KEY)
        val firstSeen = (defaults.objectForKey(FIRST_SEEN_KEY) as? String)?.toLongOrNull()
        return AppInstall(versionCode = version, freshInstall = firstSeen == version, ios = true)
    }

    private companion object {
        const val FIRST_SEEN_KEY = "vmote_first_seen_version"

        // One store per process, like Android's preferencesDataStore delegate.
        val prefsStore: DataStore<Preferences> by lazy {
            PreferenceDataStoreFactory.createWithPath(
                produceFile = {
                    val documents: NSURL? = NSFileManager.defaultManager.URLForDirectory(
                        directory = NSDocumentDirectory,
                        inDomain = NSUserDomainMask,
                        appropriateForURL = null,
                        create = true,
                        error = null,
                    )
                    (requireNotNull(documents?.path) + "/projector_prefs.preferences_pb").toPath()
                },
            )
        }
    }
}
