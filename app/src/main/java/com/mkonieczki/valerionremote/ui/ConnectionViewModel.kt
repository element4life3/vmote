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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

sealed class ConnectionUiState {
    data object Disconnected : ConnectionUiState()
    data object Searching : ConnectionUiState()
    data class Found(val projectors: List<DiscoveredProjector>) : ConnectionUiState()
    data class Connected(val ipAddress: String) : ConnectionUiState()
}

class ConnectionViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ProjectorPrefs(application)
    private val connection = ProjectorConnection(viewModelScope)

    private val _uiState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
    val uiState: StateFlow<ConnectionUiState> = _uiState.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errorEvents: SharedFlow<String> = _errorEvents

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
    }

    fun search() {
        _uiState.value = ConnectionUiState.Searching
        viewModelScope.launch {
            // ProjectorDiscovery swallows per-packet I/O errors, but creating the socket
            // itself can still fail (no network at all), and an uncaught throw here would
            // take the app down from a button tap.
            val results = try {
                ProjectorDiscovery.search()
            } catch (e: IOException) {
                _errorEvents.tryEmit("Search failed — check that Wi-Fi is on")
                emptyList()
            }
            _uiState.value = if (results.isEmpty()) {
                ConnectionUiState.Disconnected
            } else {
                ConnectionUiState.Found(results)
            }
        }
    }

    fun connectTo(ipAddress: String) {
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
                connection.send(command)
            } catch (e: IOException) {
                _errorEvents.tryEmit("Can't reach projector — check Wi-Fi")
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
