package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.DiscoveredProjector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.io.IOException

// Owns the one running discovery search, so it can be stopped, restarted, or abandoned.
// Split out of ConnectionViewModel so the state transitions can be tested on the JVM with a
// fake discover(); the view model itself needs an Application and can't be built in a test.
class ProjectorSearch(
    private val scope: CoroutineScope,
    private val discover: suspend () -> List<DiscoveredProjector>,
    private val onState: (ConnectionUiState) -> Unit,
    private val onError: (String) -> Unit
) {
    private var job: Job? = null

    fun start() {
        job?.cancel()
        onState(ConnectionUiState.Searching)
        job = scope.launch {
            // ProjectorDiscovery swallows per-packet I/O errors, but creating the socket
            // itself can still fail (no network at all), and an uncaught throw here would
            // take the app down from a button tap.
            val results = try {
                discover()
            } catch (e: IOException) {
                onError("Search failed — check that Wi-Fi is on")
                emptyList()
            }
            onState(
                if (results.isEmpty()) ConnectionUiState.NothingFound
                else ConnectionUiState.Found(results)
            )
        }
    }

    // The user backed out of the search: return to the ready screen.
    fun stop() {
        cancel()
        onState(ConnectionUiState.Disconnected)
    }

    // Abandon the search without touching the UI state — for when something else (connecting
    // by IP) is about to set it, and a late result must not overwrite that.
    fun cancel() {
        job?.cancel()
        job = null
    }
}
