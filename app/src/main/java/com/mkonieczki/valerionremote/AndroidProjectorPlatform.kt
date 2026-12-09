package com.mkonieczki.valerionremote

import android.app.Application
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.core.content.pm.PackageInfoCompat
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.LocalNetworkMonitor
import com.mkonieczki.valerionremote.net.ProjectorConnection
import com.mkonieczki.valerionremote.net.ProjectorDiscovery
import com.mkonieczki.valerionremote.net.ProjectorTransport
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.send
import com.mkonieczki.valerionremote.ui.AppInstall
import com.mkonieczki.valerionremote.ui.ProjectorPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** ConnectionViewModel's Android parts (see ProjectorPlatform): java.net sockets, DataStore, ConnectivityManager. */
class AndroidProjectorPlatform(private val app: Application) : ProjectorPlatform {
    override val prefs = ProjectorPrefs(app)

    init {
        // Before the view model's first connect asks (awaitLocalNetworkAccess).
        LocalNetworkAccess.refresh(app)
    }

    override fun openTransport(scope: CoroutineScope): ProjectorTransport = ProjectorConnection(scope)

    override suspend fun search(stopWhen: (List<DiscoveredProjector>) -> Boolean): List<DiscoveredProjector> =
        ProjectorDiscovery.search(stopWhen)

    override suspend fun sendWakeOnLan(mac: String) {
        WakeOnLan.send(mac)
    }

    override val onLocalNetwork: Flow<Boolean> = LocalNetworkMonitor(app).onLocalNetwork

    override suspend fun awaitLocalNetworkAccess() {
        LocalNetworkAccess.granted.first { it }
    }

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun appInstall(): AppInstall? {
        val info = try {
            app.packageManager.getPackageInfo(app.packageName, 0)
        } catch (e: PackageManager.NameNotFoundException) {
            return null
        }
        return AppInstall(
            versionCode = PackageInfoCompat.getLongVersionCode(info),
            freshInstall = info.firstInstallTime == info.lastUpdateTime,
        )
    }
}
