package com.mkonieczki.valerionremote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.AwolResponse
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.ProjectorConnection
import com.mkonieczki.valerionremote.net.ProjectorDiscovery
import com.mkonieczki.valerionremote.net.Recovery
import com.mkonieczki.valerionremote.net.recoveryFor
import com.mkonieczki.valerionremote.net.ProjectorPasswordRequiredException
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.retryOnIoError
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import java.io.IOException

sealed class ConnectionUiState {
    data object Disconnected : ConnectionUiState()
    data object Searching : ConnectionUiState()
    data class Found(val projectors: List<DiscoveredProjector>) : ConnectionUiState()
    data object NothingFound : ConnectionUiState()
    data class Connected(val ipAddress: String) : ConnectionUiState()
}

class ConnectionViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ProjectorPrefs(application)
    private val connection = ProjectorConnection(viewModelScope)

    private val _uiState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
    val uiState: StateFlow<ConnectionUiState> = _uiState.asStateFlow()

    // One recovery search at a time: refreshStatus() fires six commands together, and six
    // simultaneous searches would be six copies of the same three-second broadcast.
    private val recoveryMutex = Mutex()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errorEvents: SharedFlow<String> = _errorEvents

    private val projectorSearch = ProjectorSearch(
        scope = viewModelScope,
        discover = ProjectorDiscovery::search,
        onState = { _uiState.value = it },
        onError = { _errorEvents.tryEmit(it) }
    )

    // The projector's MAC for Wake-on-LAN, or null if the user hasn't entered one.
    private val _wakeMacAddress = MutableStateFlow<String?>(null)
    val wakeMacAddress: StateFlow<String?> = _wakeMacAddress.asStateFlow()

    private val _statusValues = MutableStateFlow<Map<String, String>>(emptyMap())
    val statusValues: StateFlow<Map<String, String>> = _statusValues.asStateFlow()

    init {
        viewModelScope.launch {
            connection.responses.collect { response ->
                when (response) {
                    is AwolResponse.Error -> _errorEvents.tryEmit("${response.command}: ${response.message}")
                    is AwolResponse.Success -> _statusValues.update { it + (response.command to response.value) }
                    is AwolResponse.Unrecognized -> Unit
                }
            }
        }
        viewModelScope.launch {
            // DataStore.data emits IOException if the prefs file is corrupt or unreadable.
            // viewModelScope has no exception handler, so an uncaught throw here would crash
            // the process on every launch with no way to recover short of clearing app data;
            // fall back to "no saved address" instead.
            prefs.savedIpAddress.catch { emit(null) }.first()?.let { connectTo(it) }
        }
        viewModelScope.launch {
            // Same corrupt-prefs fallback as the saved IP above.
            prefs.savedMacAddress.catch { emit(null) }.collect { _wakeMacAddress.value = it }
        }
    }

    fun search() = projectorSearch.start()

    fun stopSearch() = projectorSearch.stop()

    fun connectTo(ipAddress: String) {
        // A search still running in the background would finish after this and replace
        // Connected with its Found/NothingFound result.
        projectorSearch.cancel()
        viewModelScope.launch {
            try {
                connection.connect(ipAddress)
                prefs.saveIpAddress(ipAddress)
                _uiState.value = ConnectionUiState.Connected(ipAddress)
            } catch (e: IOException) {
                _errorEvents.tryEmit("Can't reach projector at $ipAddress — check Wi-Fi")
                _uiState.value = ConnectionUiState.Disconnected
            }
        }
    }

    fun disconnect() {
        connection.disconnect()
        viewModelScope.launch {
            try {
                // The MAC deliberately survives: disconnecting is how you reconnect after the
                // projector's address changes, and that is exactly when you would not want to
                // re-type it. "Remove" in the MAC dialog clears it.
                prefs.clearIpAddress()
            } catch (e: IOException) {
                // Forgetting the address is best-effort; the user still needs to get out.
            }
            _statusValues.value = emptyMap()
            _uiState.value = ConnectionUiState.Disconnected
        }
    }

    fun sendCommand(command: AwolCommand) {
        viewModelScope.launch {
            try {
                if (!sendOrRecover(command)) {
                    _errorEvents.tryEmit("Can't reach projector — check Wi-Fi")
                }
            } catch (e: ProjectorPasswordRequiredException) {
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
            }
        }
    }

    // A projector's DHCP lease can change while it sits in standby, and nothing about the
    // connection says so: commands just stop arriving. On failure, search once and follow the
    // result — reconnect if the projector plainly moved, otherwise leave the address alone.
    private suspend fun sendOrRecover(command: AwolCommand): Boolean {
        if (trySend(command)) return true
        val current = (uiState.value as? ConnectionUiState.Connected)?.ipAddress ?: return false

        return recoveryMutex.withLock {
            // refreshStatus() fires six commands at once; whoever got here first may already
            // have moved the connection to the projector's new address. Only retry when that
            // happened — an unconditional retry would queue behind the other five failing
            // sends before this one could even start searching.
            val addressNow = (uiState.value as? ConnectionUiState.Connected)?.ipAddress
            if (addressNow != current) return@withLock addressNow != null && trySend(command)

            val results = try {
                ProjectorDiscovery.search()
            } catch (e: IOException) {
                emptyList()
            }
            when (val recovery = recoveryFor(current, results)) {
                is Recovery.Reconnect -> {
                    _errorEvents.tryEmit("The projector's address changed — reconnecting")
                    try {
                        connection.connect(recovery.ipAddress)
                        prefs.saveIpAddress(recovery.ipAddress)
                        _uiState.value = ConnectionUiState.Connected(recovery.ipAddress)
                    } catch (e: IOException) {
                        return@withLock false
                    }
                    trySend(command)
                }
                // Several projectors and none at the old address: which one is the user's call.
                is Recovery.Choose -> {
                    _errorEvents.tryEmit("The projector's address changed — pick it again")
                    _uiState.value = ConnectionUiState.Found(recovery.projectors)
                    false
                }
                Recovery.GiveUp -> false
            }
        }
    }

    private suspend fun trySend(command: AwolCommand): Boolean = try {
        connection.send(command)
        true
    } catch (e: IOException) {
        false
    }

    /** Saves [input] as the projector's MAC; false (nothing saved) if it isn't a valid MAC. */
    fun setWakeMacAddress(input: String): Boolean {
        val mac = WakeOnLan.normalizeMac(input) ?: return false
        _wakeMacAddress.value = mac
        viewModelScope.launch {
            try {
                prefs.saveMacAddress(mac)
            } catch (e: IOException) {
                _errorEvents.tryEmit("Couldn't save the MAC address")
            }
        }
        return true
    }

    fun clearWakeMacAddress() {
        _wakeMacAddress.value = null
        viewModelScope.launch {
            try {
                prefs.clearMacAddress()
            } catch (e: IOException) {
                // Best-effort, like forgetting the IP in disconnect().
            }
        }
    }

    // A projector in standby is off the network, so the power command alone can't reach it;
    // a saved MAC lets a Wake-on-LAN packet wake it first. What the packet wakes depends on the
    // projector's settings (observed on a Visionmaster Max): by default it powers fully on, but
    // with "Network IP Control Port" enabled it only brings the network up (~1.7s) and goes back
    // to sleep unless a power command follows within seconds. So the command is retried until
    // the projector is listening, covering both.
    fun powerOn() {
        viewModelScope.launch {
            val mac = _wakeMacAddress.value
            if (mac == null) {
                if (!sendOrRecover(AwolCommands.POWER_ON)) {
                    _errorEvents.tryEmit(
                        "Can't reach the projector. If it's in standby, add its MAC address under " +
                            "Lens & Status so Power On can wake it."
                    )
                }
                return@launch
            }
            try {
                WakeOnLan.send(mac)
            } catch (e: IOException) {
                _errorEvents.tryEmit("Couldn't send the wake-up signal — check Wi-Fi")
                return@launch
            }
            try {
                retryOnIoError(windowMs = 15_000, intervalMs = 1_000) {
                    connection.send(AwolCommands.POWER_ON)
                }
            } catch (e: ProjectorPasswordRequiredException) {
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
            } catch (e: IOException) {
                // It may have woken at a different address than the one we have saved; now that
                // it's awake, a search can find it.
                if (!sendOrRecover(AwolCommands.POWER_ON)) {
                    _errorEvents.tryEmit(
                        "The projector didn't wake up. Check its MAC address under Lens & Status."
                    )
                }
            }
        }
    }

    fun refreshStatus() {
        sendCommand(AwolCommands.POWER_QUERY)
        sendCommand(AwolCommands.INPUT_QUERY)
        sendCommand(AwolCommands.SIGNAL_INFO_QUERY)
        sendCommand(AwolCommands.FAN_SPEED_QUERY)
        sendCommand(AwolCommands.TEMPERATURE_QUERY)
        sendCommand(AwolCommands.LED_STATUS_QUERY)
    }
}
