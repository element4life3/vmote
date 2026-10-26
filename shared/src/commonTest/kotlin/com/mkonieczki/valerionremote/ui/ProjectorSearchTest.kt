package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.DiscoveredProjector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

// runCurrent() is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class ProjectorSearchTest {

    private val projector = DiscoveredProjector("192.168.68.84", "%2ACKN=00:11:22:33:44:55")

    private class Recorder {
        val states = mutableListOf<ConnectionUiState>()
        val errors = mutableListOf<String>()
    }

    // The discovery result is held behind a gate so each test decides exactly when (and
    // whether) the "network" answers, instead of racing a real socket.
    private fun TestScope.searchWith(
        gate: CompletableDeferred<List<DiscoveredProjector>>,
        recorder: Recorder
    ) = ProjectorSearch(
        scope = this,
        discover = { gate.await() },
        onState = { recorder.states += it },
        onError = { recorder.errors += it }
    )

    @Test
    fun `a search with no replies ends in NothingFound`() = runTest {
        val gate = CompletableDeferred<List<DiscoveredProjector>>()
        val recorder = Recorder()
        val search = searchWith(gate, recorder)

        search.start()
        gate.complete(emptyList())
        runCurrent()

        assertEquals(
            listOf(ConnectionUiState.Searching, ConnectionUiState.NothingFound),
            recorder.states
        )
    }

    @Test
    fun `a search with replies ends in Found with those projectors`() = runTest {
        val gate = CompletableDeferred<List<DiscoveredProjector>>()
        val recorder = Recorder()
        val search = searchWith(gate, recorder)

        search.start()
        gate.complete(listOf(projector))
        runCurrent()

        assertEquals(
            listOf(ConnectionUiState.Searching, ConnectionUiState.Found(listOf(projector))),
            recorder.states
        )
    }

    @Test
    fun `a search that cannot open the network reports an error and ends in NothingFound`() = runTest {
        val recorder = Recorder()
        val search = ProjectorSearch(
            scope = this,
            discover = { throw IOException("no network") },
            onState = { recorder.states += it },
            onError = { recorder.errors += it }
        )

        search.start()
        runCurrent()

        assertEquals(ConnectionUiState.NothingFound, recorder.states.last())
        assertEquals(1, recorder.errors.size)
    }

    @Test
    fun `stop returns to Disconnected and a late reply is ignored`() = runTest {
        val gate = CompletableDeferred<List<DiscoveredProjector>>()
        val recorder = Recorder()
        val search = searchWith(gate, recorder)

        search.start()
        runCurrent()
        search.stop()
        gate.complete(listOf(projector))
        runCurrent()

        assertEquals(
            listOf(ConnectionUiState.Searching, ConnectionUiState.Disconnected),
            recorder.states
        )
    }

    @Test
    fun `cancel abandons the search without publishing any state`() = runTest {
        // Connecting by IP mid-search calls cancel(): the search must not later overwrite
        // the Connected state with Found or NothingFound.
        val gate = CompletableDeferred<List<DiscoveredProjector>>()
        val recorder = Recorder()
        val search = searchWith(gate, recorder)

        search.start()
        runCurrent()
        search.cancel()
        gate.complete(listOf(projector))
        runCurrent()

        assertEquals(listOf<ConnectionUiState>(ConnectionUiState.Searching), recorder.states)
    }

    @Test
    fun `starting again replaces the running search`() = runTest {
        val first = CompletableDeferred<List<DiscoveredProjector>>()
        val second = CompletableDeferred<List<DiscoveredProjector>>()
        val gates = ArrayDeque(listOf(first, second))
        val recorder = Recorder()
        val search = ProjectorSearch(
            scope = this,
            discover = { gates.removeFirst().await() },
            onState = { recorder.states += it },
            onError = { recorder.errors += it }
        )

        search.start()
        runCurrent()
        search.start()
        runCurrent()
        first.complete(listOf(projector))
        second.complete(emptyList())
        runCurrent()

        assertEquals(
            listOf(
                ConnectionUiState.Searching,
                ConnectionUiState.Searching,
                ConnectionUiState.NothingFound
            ),
            recorder.states
        )
    }
}
