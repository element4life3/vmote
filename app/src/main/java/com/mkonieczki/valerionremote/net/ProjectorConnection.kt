package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

// Short: the projector is on the same home network, and every command waits behind this when
// the saved address has gone stale (see ConnectionViewModel's recovery).
private const val CONNECT_TIMEOUT_MS = 1500
private const val GREETING_TIMEOUT_MS = 3000
private const val LISTEN_POLL_TIMEOUT_MS = 500

/** The projector asked for a PJLink password, which this app doesn't support. */
class ProjectorPasswordRequiredException : IOException("Projector requires a password")

// Commands travel over a TCP session on port 4352, PJLink-style — observed on the user's
// Visionmaster Max: on connect the projector sends "PJLINK 0 \r" (0 = no password), then
// answers each CR-terminated command with a CR-terminated reply, and hangs up after 30s idle.
// UDP is only for discovery (ProjectorDiscovery): the projector silently ignores commands
// sent over UDP, and ignores TCP commands that lack the trailing CR.
//
// connect() only records the address; the session opens on the first send. We don't yet know
// whether the projector accepts TCP in standby, and connecting must not be blocked by that
// when the reason to connect may be to power it on.
class ProjectorConnection(
    private val scope: CoroutineScope,
    // Reopen a session before the projector's 30s idle hang-up rather than race it: a write
    // into a connection the projector is closing can "succeed" and never be answered.
    private val sessionIdleLimitMs: Long = 25_000
) {
    private class Session(val socket: Socket) {
        @Volatile var alive = true
        @Volatile var lastWriteAt = System.currentTimeMillis()
    }

    // Written under sessionMutex; volatile because disconnect() and the listener threads
    // read them without it.
    @Volatile private var target: InetSocketAddress? = null
    @Volatile private var session: Session? = null

    // Serializes connect/send so concurrent sends (polling fires several at once) share
    // one session instead of each opening their own, and so a connect can't swap the target
    // out from under a send that is mid-way through opening a session.
    private val sessionMutex = Mutex()

    private val _responses = MutableSharedFlow<AwolResponse>(extraBufferCapacity = 32)
    val responses: SharedFlow<AwolResponse> = _responses

    suspend fun connect(ipAddress: String, port: Int = AwolCommands.PORT) = withContext(Dispatchers.IO) {
        // Resolve before touching state, so a bad address leaves any previous target intact.
        val resolved = InetSocketAddress(InetAddress.getByName(ipAddress), port)
        sessionMutex.withLock {
            closeSession()
            target = resolved
        }
    }

    suspend fun send(command: AwolCommand) = withContext(Dispatchers.IO) {
        // IOException, not IllegalStateException: callers guard sends with catch(IOException)
        // and a background-thread crash is far worse than a "can't reach projector" message.
        val bytes = (command.code + "\r").toByteArray(Charsets.US_ASCII)
        sessionMutex.withLock {
            val address = target ?: throw IOException("Not connected")
            // Failing to open a session propagates as-is: retrying an unreachable projector
            // would only double the wait for the error.
            val current = openSession(address)
            try {
                write(current, bytes)
            } catch (e: IOException) {
                // The session died between the liveness check and the write. One retry on a
                // fresh session.
                closeSession()
                write(openSession(address), bytes)
            }
        }
    }

    /**
     * Closes the current session, keeping the address, so the next send opens a fresh one. For
     * a session that stopped answering: a projector that drops off the network without FIN/RST
     * leaves writes "succeeding" into the kernel buffer for minutes, where a fresh connect
     * fails within the connect timeout.
     */
    fun dropSession() = closeSession()

    fun disconnect() {
        target = null
        closeSession()
    }

    private fun write(activeSession: Session, bytes: ByteArray) {
        val output = activeSession.socket.getOutputStream()
        output.write(bytes)
        output.flush()
        activeSession.lastWriteAt = System.currentTimeMillis()
    }

    // Caller holds sessionMutex.
    private fun openSession(address: InetSocketAddress): Session {
        session?.let { current ->
            val idleFor = System.currentTimeMillis() - current.lastWriteAt
            if (current.alive && idleFor < sessionIdleLimitMs) return current
            closeSession()
        }

        val socket = Socket()
        try {
            socket.connect(address, CONNECT_TIMEOUT_MS)
            socket.soTimeout = GREETING_TIMEOUT_MS
            val input = BufferedInputStream(socket.getInputStream())
            val greeting = readLine(input) ?: throw IOException("Projector closed the connection")
            when {
                greeting.startsWith("PJLINK 0") -> Unit
                greeting.startsWith("PJLINK 1") -> throw ProjectorPasswordRequiredException()
                else -> throw IOException("Unexpected greeting from projector: $greeting")
            }
            // From here the listener polls, so it can notice a cancelled scope (see listen()).
            socket.soTimeout = LISTEN_POLL_TIMEOUT_MS
            val opened = Session(socket)
            session = opened
            scope.launch(Dispatchers.IO) { listen(opened, input) }
            return opened
        } catch (e: IOException) {
            socket.close()
            throw e
        }
    }

    private fun closeSession() {
        session?.let {
            it.alive = false
            it.socket.close()
        }
        session = null
    }

    private fun listen(activeSession: Session, input: InputStream) {
        val line = StringBuilder()
        try {
            while (scope.isActive && activeSession.alive) {
                val b = try {
                    input.read()
                } catch (e: SocketTimeoutException) {
                    // Nothing arrived this interval. The poll timeout exists so this loop
                    // re-checks scope.isActive: closing the socket is otherwise the only way
                    // to unblock read(), so without it a cancelled scope would hold this thread
                    // and socket until the projector's idle hang-up.
                    continue
                }
                if (b == -1) break  // the projector hung up (it does after 30s idle)
                if (b == '\r'.code || b == '\n'.code) {
                    if (line.isNotEmpty()) {
                        _responses.tryEmit(AwolResponseParser.parse(line.toString()))
                        line.clear()
                    }
                } else {
                    line.append(b.toChar())
                }
            }
        } catch (e: IOException) {
            // Socket closed by disconnect()/closeSession(), or reset by the projector.
        } finally {
            activeSession.alive = false
            activeSession.socket.close()
        }
    }

    // Reads one CR- or LF-terminated line; null if the stream ends first.
    private fun readLine(input: InputStream): String? {
        val line = StringBuilder()
        while (true) {
            val b = input.read()
            if (b == -1) return if (line.isEmpty()) null else line.toString()
            if (b == '\r'.code || b == '\n'.code) {
                if (line.isNotEmpty()) return line.toString()
            } else {
                line.append(b.toChar())
            }
        }
    }
}
