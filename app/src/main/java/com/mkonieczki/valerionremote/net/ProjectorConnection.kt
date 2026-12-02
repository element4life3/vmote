package com.mkonieczki.valerionremote.net

import android.system.ErrnoException
import android.system.OsConstants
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
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

// Short: the projector is on the same home network, and every command waits behind this when
// the saved address has gone stale (see ConnectionViewModel's recovery).
private const val CONNECT_TIMEOUT_MS = 1500
private const val GREETING_TIMEOUT_MS = 3000
private const val LISTEN_POLL_TIMEOUT_MS = 500

// Commands travel over a TCP session on port 4352, PJLink-style — observed on the user's
// Visionmaster Max: on connect the projector sends "PJLINK 0 \r" (0 = no password), then
// answers each CR-terminated command with a CR-terminated reply, and hangs up after 30s idle.
// With an AWOL Link security code set it greets "PJLINK 1 <random>" instead, and openSession
// signs in first (SecurityCode.kt).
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
) : ProjectorTransport {
    private class Session(val socket: Socket, val id: Long) {
        @Volatile var alive = true
        @Volatile var lastWriteAt = System.currentTimeMillis()
    }

    // Numbers sessions for SendReceipt/dropSession. Written under sessionMutex.
    private var sessionsOpened = 0L

    // Written under sessionMutex; volatile because disconnect() and the listener threads
    // read them without it.
    @Volatile private var target: InetSocketAddress? = null
    @Volatile private var session: Session? = null

    // The AWOL Link security code to sign in with when a projector asks for one; null for none.
    // Volatile: set from the view model, read under sessionMutex by openSession.
    @Volatile private var securityCode: String? = null

    /** The code to answer a "PJLINK 1" greeting with from the next new session on; null or empty for none. */
    override fun setSecurityCode(code: String?) {
        securityCode = code?.takeIf { it.isNotEmpty() }
    }

    // Serializes connect/send so concurrent sends (polling fires several at once) share
    // one session instead of each opening their own, and so a connect can't swap the target
    // out from under a send that is mid-way through opening a session.
    private val sessionMutex = Mutex()

    private val _responses = MutableSharedFlow<AwolResponse>(extraBufferCapacity = 32)
    override val responses: SharedFlow<AwolResponse> = _responses

    override suspend fun connect(ipAddress: String, port: Int): Unit = withContext(Dispatchers.IO) {
        // Resolve before touching state, so a bad address leaves any previous target intact.
        val resolved = InetSocketAddress(InetAddress.getByName(ipAddress), port)
        sessionMutex.withLock {
            closeSession()
            target = resolved
        }
    }

    /**
     * connect(), but only if [condition] still holds once the session lock is taken: a
     * background reconnect that waited behind other sends must not retarget the connection
     * after the user disconnected or picked another projector. True if it retargeted.
     */
    override suspend fun connectIf(
        ipAddress: String,
        port: Int,
        condition: () -> Boolean,
    ): Boolean = withContext(Dispatchers.IO) {
        val resolved = InetSocketAddress(InetAddress.getByName(ipAddress), port)
        sessionMutex.withLock {
            if (!condition()) return@withLock false
            closeSession()
            target = resolved
            true
        }
    }

    /**
     * Writes [command], opening a session first if there isn't a live one. The receipt says
     * which session it went out on, and whether that session was opened (and, with a security
     * code, signed in) for this send — a sign of life that a write into a reused session isn't.
     */
    override suspend fun send(command: AwolCommand): SendReceipt = withContext(Dispatchers.IO) {
        // IOException, not IllegalStateException: callers guard sends with catch(IOException)
        // and a background-thread crash is far worse than a "can't reach projector" message.
        val bytes = (command.code + "\r").toByteArray(Charsets.US_ASCII)
        sessionMutex.withLock {
            val address = target ?: throw IOException("Not connected")
            // Failing to open a session propagates as-is: retrying an unreachable projector
            // would only double the wait for the error.
            val reused = session?.takeIf { it.isUsable() }
            val current = reused ?: openSession(address)
            try {
                write(current, bytes)
                SendReceipt(current.id, openedSession = reused == null)
            } catch (e: IOException) {
                // The session died between the liveness check and the write. One retry on a
                // fresh session.
                closeSession()
                val fresh = openSession(address)
                write(fresh, bytes)
                SendReceipt(fresh.id, openedSession = true)
            }
        }
    }

    /**
     * Closes session [sessionId] if it's still the current one, keeping the address, so the next
     * send opens a fresh one. Under the session lock, so it can't cut off a send mid-write. For
     * a session that stopped answering: a projector that drops off the network without FIN/RST
     * leaves writes "succeeding" into the kernel buffer for minutes, where a fresh connect
     * fails within the connect timeout.
     */
    override suspend fun dropSession(sessionId: Long): Unit = sessionMutex.withLock {
        // Only the session that went quiet: a newer one may already be carrying other sends.
        if (session?.id == sessionId) closeSession()
    }

    /**
     * Closes the current session, keeping the address, so the next send opens (and, with a code,
     * signs in to) a new one. Used after the code changes: a session opened with the old code
     * would otherwise take the next send without asking.
     */
    override suspend fun closeCurrentSession(): Unit = withContext(Dispatchers.IO) {
        sessionMutex.withLock { closeSession() }
    }

    override fun disconnect() {
        target = null
        closeSession()
    }

    private fun write(activeSession: Session, bytes: ByteArray) {
        val output = activeSession.socket.getOutputStream()
        output.write(bytes)
        output.flush()
        activeSession.lastWriteAt = System.currentTimeMillis()
    }

    // Whether a send can reuse this session: alive, and not about to hit the projector's idle
    // hang-up. Caller holds sessionMutex.
    private fun Session.isUsable(): Boolean =
        alive && System.currentTimeMillis() - lastWriteAt < sessionIdleLimitMs

    // Caller holds sessionMutex. Always opens a new session, closing any current one.
    private fun openSession(address: InetSocketAddress): Session {
        closeSession()

        val socket = Socket()
        try {
            try {
                socket.connect(address, CONNECT_TIMEOUT_MS)
            } catch (e: ConnectException) {
                // Refused (RST): something is awake there but not listening on the AWOL Link port.
                // Other ConnectExceptions (e.g. ENETUNREACH) stay plain failures.
                if (isRefused(e)) throw ProjectorRefusedException()
                throw e
            }
            socket.soTimeout = GREETING_TIMEOUT_MS
            val input = BufferedInputStream(socket.getInputStream())
            val greeting = try {
                readLine(input)
            } catch (e: SocketTimeoutException) {
                // Let in but not greeted: another device holds the projector's one session.
                throw ProjectorBusyException()
            } ?: throw IOException("Projector closed the connection")
            when (val parsed = parseGreeting(greeting)) {
                Greeting.Open -> Unit
                is Greeting.Challenge -> signIn(socket, input, parsed.random)
                Greeting.Refused -> throw ProjectorSecurityCodeNeededException()
                is Greeting.Unexpected -> throw IOException("Unexpected greeting from projector: $greeting")
            }
            // From here the listener polls, so it can notice a cancelled scope (see listen()).
            socket.soTimeout = LISTEN_POLL_TIMEOUT_MS
            val opened = Session(socket, ++sessionsOpened)
            session = opened
            scope.launch(Dispatchers.IO) { listen(opened, input) }
            return opened
        } catch (e: IOException) {
            socket.close()
            throw e
        }
    }

    // Answers a "PJLINK 1 <random>" greeting (see SecurityCode.kt). Still under the greeting
    // timeout, so a projector that goes quiet here fails as an ordinary IOException. Caller holds
    // sessionMutex; on any throw openSession closes the socket.
    private fun signIn(socket: Socket, input: InputStream, random: String) {
        val code = securityCode ?: throw ProjectorSecurityCodeNeededException()
        val output = socket.getOutputStream()
        output.write((securityCodeDigest(code, random) + "\r").toByteArray(Charsets.US_ASCII))
        output.flush()
        when (val answer = readLine(input)) {
            SIGN_IN_ACCEPTED -> Unit
            SIGN_IN_REJECTED -> throw ProjectorSecurityCodeWrongException()
            null -> throw IOException("Projector closed the connection while signing in")
            else -> throw IOException("Unexpected answer to the security code: $answer")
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

// Whether [e] is a refused connection (ECONNREFUSED), not some other connect failure. Android's
// libcore puts the ErrnoException in the cause; the message names it too, as a fallback.
private fun isRefused(e: ConnectException): Boolean =
    (e.cause as? ErrnoException)?.errno == OsConstants.ECONNREFUSED ||
        e.message?.contains("ECONNREFUSED") == true
