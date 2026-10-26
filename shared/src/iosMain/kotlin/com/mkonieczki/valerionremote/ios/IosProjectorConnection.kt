package com.mkonieczki.valerionremote.ios

import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolResponse
import com.mkonieczki.valerionremote.net.AwolResponseParser
import com.mkonieczki.valerionremote.net.Greeting
import com.mkonieczki.valerionremote.net.ProjectorBusyException
import com.mkonieczki.valerionremote.net.ProjectorSecurityCodeNeededException
import com.mkonieczki.valerionremote.net.ProjectorSecurityCodeWrongException
import com.mkonieczki.valerionremote.net.ProjectorTransport
import com.mkonieczki.valerionremote.net.SIGN_IN_ACCEPTED
import com.mkonieczki.valerionremote.net.SIGN_IN_REJECTED
import com.mkonieczki.valerionremote.net.SendReceipt
import com.mkonieczki.valerionremote.net.monotonicMillis
import com.mkonieczki.valerionremote.net.parseGreeting
import com.mkonieczki.valerionremote.net.securityCodeDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlin.concurrent.Volatile

private const val CONNECT_TIMEOUT_MS = 1500
private const val GREETING_TIMEOUT_MS = 3000
private const val LISTEN_POLL_TIMEOUT_MS = 500

/**
 * The iPhone's TCP session to the projector: Android's ProjectorConnection line for line, on BSD
 * sockets (PosixSockets.kt) instead of java.net. See ProjectorConnection for the protocol and why
 * each step is the way it is.
 */
class IosProjectorConnection(
    private val scope: CoroutineScope,
    private val sessionIdleLimitMs: Long = 25_000,
) : ProjectorTransport {
    private class Session(val socket: TcpSocket, val id: Long) {
        @Volatile var alive = true
        @Volatile var lastWriteAt = monotonicMillis()
    }

    private var sessionsOpened = 0L

    @Volatile private var target: String? = null
    @Volatile private var session: Session? = null
    @Volatile private var securityCode: String? = null

    private val sessionMutex = Mutex()

    private val _responses = MutableSharedFlow<AwolResponse>(extraBufferCapacity = 32)
    override val responses: SharedFlow<AwolResponse> = _responses

    override fun setSecurityCode(code: String?) {
        securityCode = code?.takeIf { it.isNotEmpty() }
    }

    override suspend fun connect(ipAddress: String, port: Int): Unit = withContext(Dispatchers.IO) {
        val resolved = checkedAddress(ipAddress, port)
        sessionMutex.withLock {
            closeSession()
            target = resolved
        }
    }

    override suspend fun connectIf(ipAddress: String, port: Int, condition: () -> Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val resolved = checkedAddress(ipAddress, port)
            sessionMutex.withLock {
                if (!condition()) return@withLock false
                closeSession()
                target = resolved
                true
            }
        }

    override suspend fun send(command: AwolCommand): SendReceipt = withContext(Dispatchers.IO) {
        val bytes = (command.code + "\r").encodeToByteArray()
        sessionMutex.withLock {
            val address = target ?: throw IOException("Not connected")
            val reused = session?.takeIf { it.isUsable() }
            val current = reused ?: openSession(address)
            try {
                write(current, bytes)
                SendReceipt(current.id, openedSession = reused == null)
            } catch (e: IOException) {
                closeSession()
                val fresh = openSession(address)
                write(fresh, bytes)
                SendReceipt(fresh.id, openedSession = true)
            }
        }
    }

    override suspend fun dropSession(sessionId: Long): Unit = sessionMutex.withLock {
        if (session?.id == sessionId) closeSession()
    }

    override suspend fun closeCurrentSession(): Unit = withContext(Dispatchers.IO) {
        sessionMutex.withLock { closeSession() }
    }

    override fun disconnect() {
        target = null
        closeSession()
    }

    // "ip:port", after checking ip is a dotted IPv4 address (java.net resolved it here).
    private fun checkedAddress(ipAddress: String, port: Int): String {
        val parts = ipAddress.trim().split('.')
        if (parts.size != 4 || parts.any { p -> p.toIntOrNull()?.let { it in 0..255 } != true }) {
            throw IOException("Not an IPv4 address: $ipAddress")
        }
        return "${ipAddress.trim()}:$port"
    }

    private fun write(activeSession: Session, bytes: ByteArray) {
        activeSession.socket.write(bytes)
        activeSession.lastWriteAt = monotonicMillis()
    }

    private fun Session.isUsable(): Boolean =
        alive && monotonicMillis() - lastWriteAt < sessionIdleLimitMs

    private fun openSession(address: String): Session {
        closeSession()
        val socket = TcpSocket.connect(address.substringBefore(':'), address.substringAfter(':').toInt(), CONNECT_TIMEOUT_MS)
        try {
            socket.setReceiveTimeout(GREETING_TIMEOUT_MS)
            val greeting = try {
                readLine(socket)
            } catch (e: ReadTimeoutException) {
                // Let in but not greeted: another device holds the projector's one session.
                throw ProjectorBusyException()
            } ?: throw IOException("Projector closed the connection")
            when (val parsed = parseGreeting(greeting)) {
                Greeting.Open -> Unit
                is Greeting.Challenge -> signIn(socket, parsed.random)
                Greeting.Refused -> throw ProjectorSecurityCodeNeededException()
                is Greeting.Unexpected -> throw IOException("Unexpected greeting from projector: $greeting")
            }
            socket.setReceiveTimeout(LISTEN_POLL_TIMEOUT_MS)
            val opened = Session(socket, ++sessionsOpened)
            session = opened
            scope.launch(Dispatchers.IO) { listen(opened) }
            return opened
        } catch (e: IOException) {
            socket.release()
            throw e
        }
    }

    private fun signIn(socket: TcpSocket, random: String) {
        val code = securityCode ?: throw ProjectorSecurityCodeNeededException()
        socket.write((securityCodeDigest(code, random) + "\r").encodeToByteArray())
        when (val answer = readLine(socket)) {
            SIGN_IN_ACCEPTED -> Unit
            SIGN_IN_REJECTED -> throw ProjectorSecurityCodeWrongException()
            null -> throw IOException("Projector closed the connection while signing in")
            else -> throw IOException("Unexpected answer to the security code: $answer")
        }
    }

    // Stops the session; its listener, which owns the socket from here, closes it (see TcpSocket).
    private fun closeSession() {
        session?.let {
            it.alive = false
            it.socket.shutdown()
        }
        session = null
    }

    private fun listen(activeSession: Session) {
        val line = StringBuilder()
        try {
            while (scope.isActive && activeSession.alive) {
                val b = activeSession.socket.read()
                if (b == TcpSocket.TIMED_OUT) continue
                if (b == -1) break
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
            // Shut down by closeSession(), or reset by the projector.
        } finally {
            activeSession.alive = false
            activeSession.socket.release()
        }
    }

    // One CR- or LF-terminated line; null if the stream ends first. A timeout is an IOException,
    // like java.net's SocketTimeoutException.
    private fun readLine(socket: TcpSocket): String? {
        val line = StringBuilder()
        while (true) {
            val b = socket.read()
            if (b == TcpSocket.TIMED_OUT) throw ReadTimeoutException()
            if (b == -1) return if (line.isEmpty()) null else line.toString()
            if (b == '\r'.code || b == '\n'.code) {
                if (line.isNotEmpty()) return line.toString()
            } else {
                line.append(b.toChar())
            }
        }
    }
}

// readLine's timeout, told apart from other failures so a silent greeting can mean busy.
private class ReadTimeoutException : IOException("Projector didn't answer in time")
