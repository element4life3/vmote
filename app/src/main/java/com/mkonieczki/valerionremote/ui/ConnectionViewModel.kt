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
import com.mkonieczki.valerionremote.net.ProjectorPasswordRequiredException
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
    data object NothingFound : ConnectionUiState()
    data class Connected(val ipAddress: String) : ConnectionUiState()
}

class ConnectionViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = ProjectorPrefs(application)
    private val connection = ProjectorConnection(viewModelScope)

    private val _uiState = MutableStateFlow<ConnectionUiState>(ConnectionUiState.Disconnected)
    val uiState: StateFlow<ConnectionUiState> = _uiState.asStateFlow()

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val errorEvents: SharedFlow<String> = _errorEvents

    private val projectorSearch = ProjectorSearch(
        scope = viewModelScope,
        discover = ProjectorDiscovery::search,
        onState = { _uiState.value = it },
        onError = { _errorEvents.tryEmit(it) }
    )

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
            } catch (e: ProjectorPasswordRequiredException) {
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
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
