package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.flow.SharedFlow

/**
 * The TCP session to the projector that ConnectionViewModel sends through. Each phone has its own
 * (Android: ProjectorConnection); see that for what each call does.
 */
interface ProjectorTransport {
    /** Every line the projector sends, parsed. */
    val responses: SharedFlow<AwolResponse>

    /** The code to answer a "PJLINK 1" greeting with from the next new session on; null or empty for none. */
    fun setSecurityCode(code: String?)

    /** Records the address; the session opens on the first send. */
    suspend fun connect(ipAddress: String, port: Int = AwolCommands.PORT)

    /** [connect], but only if [condition] still holds once the session lock is taken. True if it retargeted. */
    suspend fun connectIf(ipAddress: String, port: Int = AwolCommands.PORT, condition: () -> Boolean): Boolean

    /** Writes [command], opening (and signing in to) a session first if there isn't a live one. */
    suspend fun send(command: AwolCommand): SendReceipt

    /** Closes session [sessionId] if it's still the current one. */
    suspend fun dropSession(sessionId: Long)

    /** Closes the current session, keeping the address. */
    suspend fun closeCurrentSession()

    fun disconnect()
}

/** Which session a send went out on, and whether it was opened for that send (see send). */
data class SendReceipt(val sessionId: Long, val openedSession: Boolean)
