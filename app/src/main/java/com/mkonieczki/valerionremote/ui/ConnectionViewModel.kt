package com.mkonieczki.valerionremote.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mkonieczki.valerionremote.data.ProjectorPrefs
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.AwolResponse
import com.mkonieczki.valerionremote.net.DiscoveredProjector
import com.mkonieczki.valerionremote.net.ProjectorConnection
import com.mkonieczki.valerionremote.net.ProjectorDiscovery
import com.mkonieczki.valerionremote.net.Reading
import com.mkonieczki.valerionremote.net.Recovery
import com.mkonieczki.valerionremote.net.ReplyEffect
import com.mkonieczki.valerionremote.net.ReplyRouter
import com.mkonieczki.valerionremote.net.SentKind
import com.mkonieczki.valerionremote.net.commandName
import com.mkonieczki.valerionremote.net.pruneStale
import com.mkonieczki.valerionremote.net.query
import com.mkonieczki.valerionremote.net.recoveryFor
import com.mkonieczki.valerionremote.net.replyEffect
import com.mkonieczki.valerionremote.net.ProjectorPasswordRequiredException
import com.mkonieczki.valerionremote.net.WakeOnLan
import com.mkonieczki.valerionremote.net.retryOnIoError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import java.io.IOException

private const val POLL_INTERVAL_MS = 3_000L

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

    // One recovery search at a time: several commands can fail together, and several
    // simultaneous searches would be several copies of the same three-second broadcast.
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

    // The projector's latest replies, keyed by command name ("PICT", "INPT", ...), each with
    // the time it arrived so the poll can drop anything too old to trust (see pruneStale).
    private val _readings = MutableStateFlow<Map<String, Reading>>(emptyMap())
    val statusValues: StateFlow<Map<String, String>> = _readings
        .map { readings -> readings.mapValues { it.value.value } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // Whether the projector has answered anything since connectTo. "Connected" only means an
    // address was recorded (the session opens lazily), so this is what says it's really there.
    private val _hasReplied = MutableStateFlow(false)
    val hasReplied: StateFlow<Boolean> = _hasReplied.asStateFlow()

    private val replyRouter = ReplyRouter()
    private var pollJob: Job? = null
    private var pollQueries: List<AwolCommand> = emptyList()

    init {
        viewModelScope.launch {
            connection.responses.collect { response ->
                // Replies come back in send order on the one session, so each is routed to the
                // oldest outstanding send of its name; replyEffect decides what that means.
                val command = when (response) {
                    is AwolResponse.Success -> response.command
                    is AwolResponse.Error -> response.command
                    is AwolResponse.Unrecognized -> null
                }
                val answered = command?.let { replyRouter.reply(it) }
                if (response is AwolResponse.Success) _hasReplied.value = true
                when (val effect = replyEffect(response, answered)) {
                    is ReplyEffect.Store -> {
                        val reading = Reading(effect.value, SystemClock.elapsedRealtime())
                        _readings.update { it + (effect.command to reading) }
                    }
                    is ReplyEffect.Forget -> _readings.update { it - effect.command }
                    is ReplyEffect.ShowError -> _errorEvents.tryEmit(effect.message)
                    ReplyEffect.Ignore -> Unit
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
        _hasReplied.value = false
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
        _hasReplied.value = false
        viewModelScope.launch {
            try {
                // The MAC deliberately survives: disconnecting is how you reconnect after the
                // projector's address changes, and that is exactly when you would not want to
                // re-type it. "Remove" in the MAC dialog clears it.
                prefs.clearIpAddress()
            } catch (e: IOException) {
                // Forgetting the address is best-effort; the user still needs to get out.
            }
            pollJob?.cancel()
            pollJob = null
            replyRouter.clear()
            _readings.value = emptyMap()
            _uiState.value = ConnectionUiState.Disconnected
        }
    }

    fun sendCommand(command: AwolCommand) {
        viewModelScope.launch {
            val name = command.commandName
            replyRouter.sent(name, SentKind.SETTING)
            try {
                if (!sendOrRecover(command, SentKind.SETTING)) {
                    replyRouter.unsent(name, SentKind.SETTING)
                    _errorEvents.tryEmit("Can't reach projector — check Wi-Fi")
                }
            } catch (e: ProjectorPasswordRequiredException) {
                replyRouter.unsent(name, SentKind.SETTING)
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
            }
        }
    }

    // A projector's DHCP lease can change while it sits in standby, and nothing about the
    // connection says so: commands just stop arriving. On failure, search once and follow the
    // result — reconnect if the projector plainly moved, otherwise leave the address alone.
    // [kind] is how the caller registered [command] with the reply router; whichever attempt
    // gets it out stamps it (see ReplyRouter.written).
    private suspend fun sendOrRecover(command: AwolCommand, kind: SentKind): Boolean {
        if (trySend(command, kind)) return true
        val current = (uiState.value as? ConnectionUiState.Connected)?.ipAddress ?: return false

        return recoveryMutex.withLock {
            // Several commands can fail at once; whoever got here first may already
            // have moved the connection to the projector's new address. Only retry when that
            // happened — an unconditional retry would queue behind the other failing
            // sends before this one could even start searching.
            val addressNow = (uiState.value as? ConnectionUiState.Connected)?.ipAddress
            if (addressNow != current) return@withLock addressNow != null && trySend(command, kind)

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
                    trySend(command, kind)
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

    // sendOrRecover for a user's command, registered with the router like sendCommand's.
    private suspend fun sendOrRecoverSetting(command: AwolCommand): Boolean {
        val name = command.commandName
        replyRouter.sent(name, SentKind.SETTING)
        val sent = try {
            sendOrRecover(command, SentKind.SETTING)
        } catch (e: IOException) {
            replyRouter.unsent(name, SentKind.SETTING)
            throw e
        }
        if (!sent) replyRouter.unsent(name, SentKind.SETTING)
        return sent
    }

    // A successful write stamps the send's reply-router entry (registered by the caller as
    // [kind]), so its reply timeout counts from now, not from however long it waited to get out.
    private suspend fun trySend(command: AwolCommand, kind: SentKind): Boolean = try {
        connection.send(command)
        replyRouter.written(command.commandName, kind)
        true
    } catch (e: IOException) {
        false
    } catch (e: CancellationException) {
        // A poll stopped while this waited to go out, or just after it went. Which, we can't
        // tell; stamped, the entry ages out like any send, where unstamped it never would.
        replyRouter.written(command.commandName, kind)
        throw e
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
                if (!sendOrRecoverSetting(AwolCommands.POWER_ON)) {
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
            val name = AwolCommands.POWER_ON.commandName
            try {
                retryOnIoError(windowMs = 15_000, intervalMs = 1_000) {
                    // Registered per attempt, so the Status tab's POWR query can't be answered by
                    // Power On's reply (or the other way round); a failed attempt reached nothing.
                    replyRouter.sent(name, SentKind.SETTING)
                    try {
                        connection.send(AwolCommands.POWER_ON)
                        replyRouter.written(name, SentKind.SETTING)
                    } catch (e: IOException) {
                        replyRouter.unsent(name, SentKind.SETTING)
                        throw e
                    }
                }
            } catch (e: ProjectorPasswordRequiredException) {
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
            } catch (e: IOException) {
                // It may have woken at a different address than the one we have saved; now that
                // it's awake, a search can find it.
                if (!sendOrRecoverSetting(AwolCommands.POWER_ON)) {
                    _errorEvents.tryEmit(
                        "The projector didn't wake up. Check its MAC address under Lens & Status."
                    )
                }
            }
        }
    }

    // While a tab is on screen it polls the readings it shows (see PollWhileVisible). The job is
    // returned so a screen stops only its own poll: the next tab's poll may already have started.
    fun startPolling(queries: List<AwolCommand>): Job {
        pollJob?.cancel()
        pollQueries = queries
        val job = viewModelScope.launch {
            while (isActive) {
                pollOnce(queries)
                delay(POLL_INTERVAL_MS)
            }
        }
        pollJob = job
        return job
    }

    fun stopPolling(job: Job) {
        job.cancel()
        if (pollJob === job) {
            pollJob = null
            pollQueries = emptyList()
        }
    }

    /** One poll round right now, e.g. for pull-to-refresh. */
    fun pollNow() {
        val queries = pollQueries
        viewModelScope.launch { pollOnce(queries) }
    }

    private suspend fun pollOnce(queries: List<AwolCommand>) {
        if (uiState.value !is ConnectionUiState.Connected) return
        // Drop anything already too old to trust before this round adds to it, not just after.
        _readings.update { pruneStale(it, SystemClock.elapsedRealtime()) }
        // Stop at the first failure: an unreachable projector would otherwise cost a connect
        // timeout per query, every round.
        for (query in queries) {
            if (!quietQuery(query)) break
        }
        _readings.update { pruneStale(it, SystemClock.elapsedRealtime()) }
    }

    // Background reads never show an error and never start an address search: in standby the
    // projector is simply off the network, and the keys going dark says so.
    private suspend fun quietQuery(query: AwolCommand): Boolean {
        val name = query.commandName
        replyRouter.sent(name, SentKind.QUERY)
        val sent = trySend(query, SentKind.QUERY)
        if (!sent) replyRouter.unsent(name, SentKind.QUERY)
        return sent
    }

    /** Sends a setting, then reads it straight back so its key lights without waiting for the poll. */
    fun sendSetting(command: AwolCommand) {
        viewModelScope.launch {
            val name = command.commandName
            replyRouter.sent(name, SentKind.SETTING)
            try {
                if (!sendOrRecover(command, SentKind.SETTING)) {
                    replyRouter.unsent(name, SentKind.SETTING)
                    _errorEvents.tryEmit("Can't reach projector — check Wi-Fi")
                    return@launch
                }
            } catch (e: ProjectorPasswordRequiredException) {
                replyRouter.unsent(name, SentKind.SETTING)
                _errorEvents.tryEmit("The projector requires a password, which this app doesn't support")
                return@launch
            }
            quietQuery(command.query)
        }
    }
}
