package com.mkonieczki.valerionremote.net

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

private const val OLD = "192.168.68.69"
private const val NEW = "192.168.68.79"
private const val OTHER = "192.168.68.80"

private fun projector(ip: String) = DiscoveredProjector(ip, "%2ACKN=VisionMaster Max x Valerion Visionmaster")

// A scripted network for wakeRounds. A search takes 3 s of virtual time, like the real one, unless
// [searchTakesMs] says it stopped early (the real one stops once the saved address answers).
private class Network(var address: String? = OLD) {
    val sends = mutableListOf<Pair<Long, String?>>()  // (virtual time, address sent to)
    val searches = mutableListOf<Long>()
    val switches = mutableListOf<String>()
    var ours = true
    // Throw from here to fail a send. Default: every send gets through.
    var onSend: suspend (attempt: Int, address: String?) -> Unit = { _, _ -> }
    var onSearch: (attempt: Int) -> List<DiscoveredProjector> = { emptyList() }
    var onSwitch: (attempt: Int, ip: String) -> Boolean = { _, _ -> true }
    var searchTakesMs: (attempt: Int) -> Long = { 3_000 }
    val searchedFor = mutableListOf<String>()
}

// The saved address is taken by another device (it refuses) or silent; only NEW answers.
private val onlyNewAnswers: suspend (Int, String?) -> Unit = { _, address ->
    if (address != NEW) throw IOException("Connection refused")
}

@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun TestScope.wake(net: Network, windowMs: Long = 22_000): WakeRoundsResult = wakeRounds(
    windowMs = windowMs,
    intervalMs = 1_000,
    switchGraceMs = 6_000,
    now = { currentTime },
    currentAddress = { net.address },
    stillOurs = { net.ours },
    trySend = {
        net.sends += currentTime to net.address
        net.onSend(net.sends.size, net.address)
    },
    search = { savedAddress ->
        net.searches += currentTime
        net.searchedFor += savedAddress
        delay(net.searchTakesMs(net.searches.size))
        net.onSearch(net.searches.size)
    },
    switchTo = { ip ->
        net.switches += ip
        net.onSwitch(net.switches.size, ip).also { if (it) net.address = ip }
    },
)

// currentTime is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class WakeRoundsTest {

    @Test
    fun `address unchanged - the first send gets through and nothing is searched`() = runTest {
        val net = Network()
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals<List<Pair<Long, String?>>>(listOf(0L to OLD), net.sends)
        assertTrue(net.searches.isEmpty())
        assertEquals(0L, currentTime)
    }

    @Test
    fun `moved - switched to once the grace period is over - and sent there at once`() = runTest {
        // Observed 2026-09-28: after a day in standby the router gave .69 to another device and
        // the projector woke at .79. The first search (ends at 3 s) is inside the 6 s grace the
        // saved address gets; the second (ends at 7 s) switches.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW), net.switches)
        assertEquals<List<Pair<Long, String?>>>(listOf(0L to OLD, 4_000L to OLD, 7_000L to NEW), net.sends)
        assertEquals(7_000L, currentTime)
    }

    @Test
    fun `moved - only the third search finds it`() = runTest {
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { attempt -> if (attempt < 3) emptyList() else listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        // Each unanswered round: send, 3 s search, 1 s wait.
        assertEquals(listOf(0L, 4_000L, 8_000L), net.searches)
        assertEquals<List<Pair<Long, String?>>>(listOf(0L to OLD, 4_000L to OLD, 8_000L to OLD, 11_000L to NEW), net.sends)
    }

    @Test
    fun `answering the search from the saved address means no switch - it keeps retrying there`() = runTest {
        // The projector serves one TCP session at a time: a send can fail while it's right there.
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("busy") }
            onSearch = { listOf(projector(OLD)) }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertTrue(net.switches.isEmpty())
        // It answered the search, so each retry goes straight out: sends at 0, 3, 6 and 9 s.
        assertEquals(listOf(0L, 3_000L, 6_000L, 9_000L), net.sends.map { it.first })
    }

    @Test
    fun `two projectors - one at the saved address - no chooser - keeps retrying`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("busy") }
            onSearch = { listOf(projector(OLD), projector(OTHER)) }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertTrue(net.switches.isEmpty())
    }

    @Test
    fun `two projectors - none at the saved address - the user picks`() = runTest {
        val found = listOf(projector(NEW), projector(OTHER))
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { found }
        }
        assertEquals(WakeRoundsResult.Choose(found), wake(net))
        assertTrue(net.switches.isEmpty())
        // Not from the first search (inside the grace period): the saved one may just be slow.
        assertEquals(2, net.sends.size)
    }

    @Test
    fun `a projector asking for its code ends the rounds at once`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw ProjectorSecurityCodeNeededException() } }
        val error = runCatching { wake(net) }.exceptionOrNull()
        assertTrue(error is ProjectorSecurityCodeNeededException, "was $error")
        assertEquals(1, net.sends.size)
        assertTrue(net.searches.isEmpty())
    }

    @Test
    fun `a projector busy with another device ends the rounds at once`() = runTest {
        // It answered the connection, so it's awake at this address: searching can't help.
        val net = Network().apply { onSend = { _, _ -> throw ProjectorBusyException() } }
        val error = runCatching { wake(net) }.exceptionOrNull()
        assertTrue(error is ProjectorBusyException, "was $error")
        assertEquals(1, net.sends.size)
        assertTrue(net.searches.isEmpty())
    }

    @Test
    fun `a refused connection keeps searching - another device may hold the saved address`() = runTest {
        // Unlike busy, refused doesn't say the projector is here: the projector refuses with AWOL
        // Link off, but so does another device that took over its old address (2026-12-02).
        val net = Network().apply {
            onSend = { _, address -> if (address != NEW) throw ProjectorRefusedException() }
            onSearch = { listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW), net.switches)
    }

    @Test
    fun `refused all the way through is no answer`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw ProjectorRefusedException() } }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertTrue(net.switches.isEmpty())
    }

    @Test
    fun `a wrong code at the new address ends the rounds too`() = runTest {
        val net = Network().apply {
            onSend = { _, address ->
                if (address == NEW) throw ProjectorSecurityCodeWrongException()
                throw IOException("refused")
            }
            onSearch = { listOf(projector(NEW)) }
        }
        val error = runCatching { wake(net) }.exceptionOrNull()
        assertTrue(error is ProjectorSecurityCodeWrongException, "was $error")
        assertEquals(listOf(NEW), net.switches)
    }

    @Test
    fun `not ours any more after the search - abandoned without switching`() = runTest {
        // The user disconnected, connected elsewhere or pressed Power again during the search.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { ours = false; listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertTrue(net.switches.isEmpty())
    }

    @Test
    fun `switch refused because the user acted first - the next round is abandoned unsent`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { listOf(projector(NEW)) }
            // The user disconnected while it switched: switchAddressQuietly returns null (→ false).
            onSwitch = { _, _ -> ours = false; false }
        }
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertEquals(2, net.sends.size)
        assertEquals(OLD, net.address)
    }

    @Test
    fun `no address - disconnected - abandoned without sending`() = runTest {
        val net = Network(address = null)
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertTrue(net.sends.isEmpty())
    }

    @Test
    fun `nothing anywhere - NoAnswer - and no round starts past the window`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw IOException("refused") } }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 22_000))
        assertEquals(listOf(0L, 4_000L, 8_000L, 12_000L, 16_000L, 20_000L), net.sends.map { it.first })
    }

    @Test
    fun `a failed switch is retried next round - not fatal`() = runTest {
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { listOf(projector(NEW)) }
            onSwitch = { attempt, _ -> attempt >= 2 }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW, NEW), net.switches)
        assertEquals<List<Pair<Long, String?>>>(listOf(0L to OLD, 4_000L to OLD, 8_000L to OLD, 11_000L to NEW), net.sends)
    }

    @Test
    fun `a switch at the end of the window still gets its send at the new address`() = runTest {
        // It answered the search, so it's awake there: one more send is worth more than the window.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { attempt -> if (attempt < 2) emptyList() else listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net, windowMs = 5_000))
        assertEquals(7_000L to NEW, net.sends.last())
    }

    @Test
    fun `a search that fails - Wi-Fi gone counts as nothing found`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("no route") }
            onSearch = { throw IOException("network unreachable") }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 5_000))
    }

    @Test
    fun `saved address comes up during the first search - resent straight away - no wait`() = runTest {
        // The usual wake: the network is up ~1.7 s after the packet, the first send has already
        // failed on its 1.5 s connect timeout, and the search stops as soon as the saved address
        // answers. The send must follow at once: with "Network IP Control Port" on, the
        // projector sleeps again unless the command comes quickly.
        val net = Network().apply {
            onSend = { _, _ ->
                if (currentTime < 1_700) {
                    delay(1_500)
                    throw IOException("connect timed out")
                }
            }
            searchTakesMs = { 1_000 }
            onSearch = { listOf(projector(OLD)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(0L, 2_500L), net.sends.map { it.first })
        assertEquals(listOf(OLD), net.searchedFor)
    }

    @Test
    fun `another projector answering inside the grace period is not switched to`() = runTest {
        // Two projectors at home: the user's is slow to come up; the other is already on.
        val net = Network().apply {
            onSend = { _, address -> if (address == OLD && currentTime < 5_000) throw IOException("not up yet") }
            onSearch = { attempt -> if (attempt == 1) listOf(projector(OTHER)) else listOf(projector(OLD), projector(OTHER)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertTrue(net.switches.isEmpty())
        assertEquals<List<Pair<Long, String?>>>(listOf(0L to OLD, 4_000L to OLD, 7_000L to OLD), net.sends)
    }

    @Test
    fun `the chooser waits for the grace period too`() = runTest {
        val found = listOf(projector(NEW), projector(OTHER))
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { found }
        }
        assertEquals(WakeRoundsResult.Choose(found), wake(net))
        assertEquals(listOf(0L, 4_000L), net.searches)
    }

    @Test
    fun `a search made stale by an address change meanwhile is not acted on`() = runTest {
        // A key press's recovery moved the connection to NEW during the search: the search was
        // about OLD, so it must not switch anywhere; the next round goes to NEW at once.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { attempt ->
                if (attempt == 2) address = NEW
                listOf(projector(OTHER))
            }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertTrue(net.switches.isEmpty())
        assertEquals(7_000L to NEW, net.sends.last())
    }

    @Test
    fun `past the window - only one more switch gets a send`() = runTest {
        // Searches that keep finding a different lone projector must not keep it going forever.
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { attempt ->
                if (attempt > 20) throw AssertionError("still searching after 20 rounds")
                listOf(projector(if (attempt % 2 == 1) NEW else OTHER))
            }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertEquals(listOf(0L, 4_000L, 7_000L, 10_000L, 13_000L), net.sends.map { it.first })
        assertEquals(listOf(OTHER, NEW, OTHER), net.switches)
    }

    @Test
    fun `leaving just as the window ends is Abandoned - not NoAnswer`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { listOf(projector(NEW)) }
            // The user disconnected while it switched: switchAddressQuietly returns null (→ false).
            onSwitch = { _, _ -> ours = false; false }
        }
        assertEquals(WakeRoundsResult.Abandoned, wake(net, windowMs = 7_000))
    }
}
