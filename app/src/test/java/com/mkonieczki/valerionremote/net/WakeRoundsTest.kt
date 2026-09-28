package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private const val OLD = "192.168.68.69"
private const val NEW = "192.168.68.79"
private const val OTHER = "192.168.68.80"

private fun projector(ip: String) = DiscoveredProjector(ip, "%2ACKN=VisionMaster Max x Valerion Visionmaster")

// A scripted network for wakeRounds. Each search takes 3 s of virtual time, like the real one.
private class Network(var address: String? = OLD) {
    val sends = mutableListOf<Pair<Long, String?>>()  // (virtual time, address sent to)
    val searches = mutableListOf<Long>()
    val switches = mutableListOf<String>()
    var ours = true
    // Throw from here to fail a send. Default: every send gets through.
    var onSend: (attempt: Int, address: String?) -> Unit = { _, _ -> }
    var onSearch: (attempt: Int) -> List<DiscoveredProjector> = { emptyList() }
    var onSwitch: (attempt: Int, ip: String) -> Boolean = { _, _ -> true }
}

// The saved address is taken by another device (it refuses) or silent; only NEW answers.
private val onlyNewAnswers: (Int, String?) -> Unit = { _, address ->
    if (address != NEW) throw IOException("Connection refused")
}

@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun TestScope.wake(net: Network, windowMs: Long = 22_000): WakeRoundsResult = wakeRounds(
    windowMs = windowMs,
    intervalMs = 1_000,
    now = { currentTime },
    currentAddress = { net.address },
    stillOurs = { net.ours },
    trySend = {
        net.sends += currentTime to net.address
        net.onSend(net.sends.size, net.address)
    },
    search = {
        net.searches += currentTime
        delay(3_000)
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
        assertEquals(listOf(0L to OLD), net.sends)
        assertTrue(net.searches.isEmpty())
        assertEquals(0L, currentTime)
    }

    @Test
    fun `moved - found by the first search, switched to and sent there at once`() = runTest {
        // Observed 2026-09-28: after a day in standby the router gave .69 to another device and
        // the projector woke at .79.
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { listOf(projector(NEW)) }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW), net.switches)
        assertEquals(listOf(0L to OLD, 3_000L to NEW), net.sends)
        assertEquals(3_000L, currentTime)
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
        assertEquals(listOf(0L to OLD, 4_000L to OLD, 8_000L to OLD, 11_000L to NEW), net.sends)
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
        assertEquals(3, net.sends.size)
    }

    @Test
    fun `two projectors, one at the saved address - no chooser, keeps retrying`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("busy") }
            onSearch = { listOf(projector(OLD), projector(OTHER)) }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 10_000))
        assertTrue(net.switches.isEmpty())
    }

    @Test
    fun `two projectors, none at the saved address - the user picks`() = runTest {
        val found = listOf(projector(NEW), projector(OTHER))
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("refused") }
            onSearch = { found }
        }
        assertEquals(WakeRoundsResult.Choose(found), wake(net))
        assertTrue(net.switches.isEmpty())
        assertEquals(1, net.sends.size)
    }

    @Test
    fun `a projector asking for its code ends the rounds at once`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw ProjectorSecurityCodeNeededException() } }
        val error = runCatching { wake(net) }.exceptionOrNull()
        assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
        assertEquals(1, net.sends.size)
        assertTrue(net.searches.isEmpty())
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
        assertTrue("was $error", error is ProjectorSecurityCodeWrongException)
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
        assertEquals(1, net.sends.size)
        assertEquals(OLD, net.address)
    }

    @Test
    fun `no address (disconnected) - abandoned without sending`() = runTest {
        val net = Network(address = null)
        assertEquals(WakeRoundsResult.Abandoned, wake(net))
        assertTrue(net.sends.isEmpty())
    }

    @Test
    fun `nothing anywhere - NoAnswer, and no round starts past the window`() = runTest {
        val net = Network().apply { onSend = { _, _ -> throw IOException("refused") } }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 22_000))
        assertEquals(listOf(0L, 4_000L, 8_000L, 12_000L, 16_000L, 20_000L), net.sends.map { it.first })
    }

    @Test
    fun `a failed switch is retried next round, not fatal`() = runTest {
        val net = Network().apply {
            onSend = onlyNewAnswers
            onSearch = { listOf(projector(NEW)) }
            onSwitch = { attempt, _ -> attempt >= 2 }
        }
        assertEquals(WakeRoundsResult.Sent, wake(net))
        assertEquals(listOf(NEW, NEW), net.switches)
        assertEquals(listOf(0L to OLD, 4_000L to OLD, 7_000L to NEW), net.sends)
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
    fun `a search that fails (Wi-Fi gone) counts as nothing found`() = runTest {
        val net = Network().apply {
            onSend = { _, _ -> throw IOException("no route") }
            onSearch = { throw IOException("network unreachable") }
        }
        assertEquals(WakeRoundsResult.NoAnswer, wake(net, windowMs = 5_000))
    }
}
