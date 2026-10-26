package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.Closeable
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

// A stand-in for the projector, speaking what the real Visionmaster Max was observed to
// speak on 2026-09-18: TCP on 4352, a "PJLINK 0 \r" greeting on connect, one command per
// CR-terminated line, one CR-terminated reply per command.
private class FakeProjector(private val greeting: String = "PJLINK 0 \r") : Closeable {
    private val server = ServerSocket(0, 50, InetAddress.getLoopbackAddress()).apply { soTimeout = 3000 }
    val port: Int get() = server.localPort

    fun accept(): Socket = server.accept().also {
        it.soTimeout = 3000
        it.getOutputStream().write(greeting.toByteArray(Charsets.US_ASCII))
    }

    // Returns the command exactly as sent, terminator included.
    fun readCommand(socket: Socket): String {
        val input = socket.getInputStream()
        val bytes = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) break
            bytes.append(b.toChar())
            if (b == '\r'.code) break
        }
        return bytes.toString()
    }

    fun reply(socket: Socket, text: String) = socket.getOutputStream().write(text.toByteArray(Charsets.US_ASCII))

    override fun close() = server.close()
}

class ProjectorConnectionTest {

    @Test
    fun `send opens a TCP session and writes the command terminated by CR`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val received = async(Dispatchers.IO) { fake.accept().use { fake.readCommand(it) } }

            connection.send(AwolCommands.POWER_ON)

            // The CR is required: the real projector ignores a command without it.
            assertEquals("%1POWR 1\r", received.await())
            connection.disconnect()
        }
    }

    @Test
    fun `replies are parsed and published, and the greeting is not`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)

            // Subscribe BEFORE triggering the exchange: `responses` has replay = 0, so a reply
            // emitted with no collector attached would be dropped and the await would hang.
            val subscribed = CompletableDeferred<Unit>()
            val firstResponse = async {
                connection.responses.onSubscription { subscribed.complete(Unit) }.take(1).toList().single()
            }
            subscribed.await()

            val projectorSide = async(Dispatchers.IO) {
                fake.accept().also { fake.readCommand(it); fake.reply(it, "%1POWR=1\r") }
            }
            connection.send(AwolCommands.POWER_QUERY)

            assertEquals(AwolResponse.Success("%1", "POWR", "1"), firstResponse.await())
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `replies arriving together are published separately`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)

            val subscribed = CompletableDeferred<Unit>()
            val responses = async {
                connection.responses.onSubscription { subscribed.complete(Unit) }.take(2).toList()
            }
            subscribed.await()

            val projectorSide = async(Dispatchers.IO) {
                fake.accept().also { fake.readCommand(it); fake.reply(it, "%1POWR=1\r%1INPT=30\r") }
            }
            connection.send(AwolCommands.POWER_QUERY)

            assertEquals(
                listOf(AwolResponse.Success("%1", "POWR", "1"), AwolResponse.Success("%1", "INPT", "30")),
                responses.await()
            )
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `a session the projector hung up on is reopened for the next send`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val firstClosed = CompletableDeferred<Unit>()

            val projectorSide = async(Dispatchers.IO) {
                val first = fake.accept()
                val firstCommand = fake.readCommand(first)
                first.close()  // what the real projector does after 30s idle
                firstClosed.complete(Unit)
                val secondCommand = fake.accept().use { fake.readCommand(it) }
                firstCommand to secondCommand
            }

            connection.send(AwolCommands.POWER_QUERY)
            firstClosed.await()
            // Give the connection's reader a moment to see the hang-up on loopback.
            withContext(Dispatchers.IO) { Thread.sleep(300) }
            connection.send(AwolCommands.INPUT_QUERY)

            assertEquals("%1POWR ?\r" to "%1INPT ?\r", projectorSide.await())
            connection.disconnect()
        }
    }

    @Test
    fun `a dropped session is replaced on the next send`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)

            // The fake never hangs up (like a projector that went silent without FIN/RST), so a
            // second accept() only succeeds if dropSession made the connection open a new one.
            val projectorSide = async(Dispatchers.IO) {
                val first = fake.accept()
                val firstCommand = fake.readCommand(first)
                val secondCommand = fake.accept().use { fake.readCommand(it) }
                first.close()
                firstCommand to secondCommand
            }

            val first = connection.send(AwolCommands.POWER_QUERY)
            connection.dropSession(first.sessionId)
            val second = connection.send(AwolCommands.INPUT_QUERY)

            assertEquals("%1POWR ?\r" to "%1INPT ?\r", projectorSide.await())
            assertTrue(first.openedSession)
            assertTrue(second.openedSession)
            assertTrue(first.sessionId != second.sessionId)
            connection.disconnect()
        }
    }

    @Test
    fun `a send on a live session reuses it and says so`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) {
                fake.accept().use { fake.readCommand(it) + fake.readCommand(it) }
            }

            val first = connection.send(AwolCommands.POWER_QUERY)
            val second = connection.send(AwolCommands.INPUT_QUERY)

            assertEquals("%1POWR ?\r%1INPT ?\r", projectorSide.await())
            assertTrue(first.openedSession)
            assertFalse(second.openedSession)
            assertEquals(first.sessionId, second.sessionId)
            connection.disconnect()
        }
    }

    @Test
    fun `dropping a session that was already replaced leaves the current one alone`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) {
                val first = fake.accept()
                fake.readCommand(first)
                // Second session carries both later commands only if the stale drop missed it.
                val result = fake.accept().use { fake.readCommand(it) + fake.readCommand(it) }
                first.close()
                result
            }

            val old = connection.send(AwolCommands.POWER_QUERY)
            connection.dropSession(old.sessionId)
            connection.send(AwolCommands.INPUT_QUERY)
            connection.dropSession(old.sessionId)  // stale: must not close the new session
            val third = connection.send(AwolCommands.PICTURE_MODE_QUERY)

            assertEquals("%1INPT ?\r%3PICT ?\r", projectorSide.await())
            assertFalse(third.openedSession)
            connection.disconnect()
        }
    }

    @Test
    fun `connectIf leaves the target alone when its condition no longer holds`() = runTest {
        FakeProjector().use { current ->
            FakeProjector().use { other ->
                val connection = ProjectorConnection(backgroundScope)
                connection.connect("127.0.0.1", current.port)

                // The user picked another projector (or disconnected) while a background
                // reconnect waited: it must not retarget.
                val switched = connection.connectIf("127.0.0.1", other.port) { false }
                val received = async(Dispatchers.IO) { current.accept().use { current.readCommand(it) } }
                connection.send(AwolCommands.POWER_QUERY)

                assertFalse(switched)
                assertEquals("%1POWR ?\r", received.await())
                connection.disconnect()
            }
        }
    }

    @Test
    fun `connectIf retargets when its condition holds`() = runTest {
        FakeProjector().use { current ->
            FakeProjector().use { other ->
                val connection = ProjectorConnection(backgroundScope)
                connection.connect("127.0.0.1", current.port)

                val switched = connection.connectIf("127.0.0.1", other.port) { true }
                val received = async(Dispatchers.IO) { other.accept().use { other.readCommand(it) } }
                connection.send(AwolCommands.POWER_QUERY)

                assertTrue(switched)
                assertEquals("%1POWR ?\r", received.await())
                connection.disconnect()
            }
        }
    }

    @Test
    fun `a session idle past the limit is replaced before the projector drops it`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope, sessionIdleLimitMs = 100)
            connection.connect("127.0.0.1", fake.port)

            // The fake never hangs up, so a second accept() only succeeds if the connection
            // opened a new session on its own.
            val projectorSide = async(Dispatchers.IO) {
                val first = fake.accept()
                val firstCommand = fake.readCommand(first)
                val secondCommand = fake.accept().use { fake.readCommand(it) }
                first.close()
                firstCommand to secondCommand
            }

            connection.send(AwolCommands.POWER_QUERY)
            withContext(Dispatchers.IO) { Thread.sleep(250) }
            connection.send(AwolCommands.INPUT_QUERY)

            assertEquals("%1POWR ?\r" to "%1INPT ?\r", projectorSide.await())
            connection.disconnect()
        }
    }

    @Test
    fun `with a code set, the digest goes on its own line before the command`() = runTest {
        FakeProjector(greeting = "PJLINK 1 9c3d2438\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) {
                fake.accept().use { socket ->
                    val digestLine = fake.readCommand(socket)
                    fake.reply(socket, "PJLINK 1 OK\r")
                    digestLine to fake.readCommand(socket)
                }
            }

            connection.send(AwolCommands.POWER_QUERY)

            assertEquals("f1baa6e67bda0fb729c59f7c3eaeb866\r" to "%1POWR ?\r", projectorSide.await())
            connection.disconnect()
        }
    }

    @Test
    fun `a wrong code fails with its own IOException`() = runTest {
        FakeProjector(greeting = "PJLINK 1 9c3d2438\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("9999")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) {
                fake.accept().also { socket ->
                    fake.readCommand(socket)
                    fake.reply(socket, "PJLINK ERRA\r")
                }
            }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is ProjectorSecurityCodeWrongException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `a projector that wants a code, with none set, fails with its own IOException`() = runTest {
        FakeProjector(greeting = "PJLINK 1 498e4a67\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept() }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `an ERRA greeting counts as a code being needed`() = runTest {
        FakeProjector(greeting = "PJLINK ERRA\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept() }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `a saved code is ignored by a projector that no longer has one`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val received = async(Dispatchers.IO) { fake.accept().use { fake.readCommand(it) } }

            connection.send(AwolCommands.POWER_QUERY)

            // No digest line: the first thing the projector reads is the command.
            assertEquals("%1POWR ?\r", received.await())
            connection.disconnect()
        }
    }

    @Test
    fun `silence after the digest is an ordinary IOException, not a wrong code`() = runTest {
        FakeProjector(greeting = "PJLINK 1 9c3d2438\r").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.setSecurityCode("1234")
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept().also { fake.readCommand(it) } }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is IOException)
            assertTrue("was $error", error !is ProjectorSecurityCodeWrongException)
            assertTrue("was $error", error !is ProjectorSecurityCodeNeededException)
            // It greeted us: the session was ours, so silence now isn't another device's doing.
            assertTrue("was $error", error !is ProjectorBusyException)
            projectorSide.await().close()
            connection.disconnect()
        }
    }

    @Test
    fun `closeCurrentSession makes the next send open a fresh session`() = runTest {
        FakeProjector().use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val first = async(Dispatchers.IO) { fake.accept().also { fake.readCommand(it) } }
            val firstReceipt = connection.send(AwolCommands.POWER_QUERY)
            val firstSocket = first.await()

            connection.closeCurrentSession()
            val second = async(Dispatchers.IO) { fake.accept().use { fake.readCommand(it) } }
            val secondReceipt = connection.send(AwolCommands.POWER_QUERY)

            assertEquals("%1POWR ?\r", second.await())
            assertTrue(secondReceipt.openedSession)
            assertTrue(secondReceipt.sessionId != firstReceipt.sessionId)
            firstSocket.close()
            connection.disconnect()
        }
    }

    @Test
    fun `a projector that lets us connect but never greets is busy`() = runTest {
        // What the Visionmaster Max does while another app holds its one session (2026-10-26):
        // the connection is let in, then nothing is said until the other session ends. A
        // listening socket that never accepts does the same.
        ServerSocket(0, 50, InetAddress.getLoopbackAddress()).use { server ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", server.localPort)

            val error = withContext(Dispatchers.IO) {
                runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()
            }

            assertTrue("was $error", error is ProjectorBusyException)
            connection.disconnect()
        }
    }

    @Test
    fun `a projector that hangs up instead of greeting is not busy`() = runTest {
        FakeProjector(greeting = "").use { fake ->
            val connection = ProjectorConnection(backgroundScope)
            connection.connect("127.0.0.1", fake.port)
            val projectorSide = async(Dispatchers.IO) { fake.accept().close() }

            val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

            assertTrue("was $error", error is IOException)
            assertTrue("was $error", error !is ProjectorBusyException)
            projectorSide.await()
            connection.disconnect()
        }
    }

    @Test
    fun `send to a projector that isn't listening fails with IOException`() = runTest {
        val closedPort = ServerSocket(0, 50, InetAddress.getLoopbackAddress()).use { it.localPort }
        val connection = ProjectorConnection(backgroundScope)
        connection.connect("127.0.0.1", closedPort)

        val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

        assertTrue("was $error", error is IOException)
        connection.disconnect()
    }

    @Test
    fun `send before connect fails with IOException`() = runTest {
        val connection = ProjectorConnection(backgroundScope)

        val error = runCatching { connection.send(AwolCommands.POWER_QUERY) }.exceptionOrNull()

        assertTrue("was $error", error is IOException)
    }
}
