package com.mkonieczki.valerionremote.net

// Whether the projector can take commands right now, derived from what the app already knows.
// "Connected" only means an address is saved (there's deliberately no startup handshake: a
// projector in standby is off the network, and a handshake would block reaching Power On), so
// this is what says whether anything will respond. Kept free of Android so it can be unit-tested;
// see .superpowers/sdd/projector-off/design.md.

enum class ProjectorAvailability {
    /** Right after connecting, before the first poll result: shown as nothing, to avoid a flash. */
    Unknown,
    On,
    /** Nothing answered the last poll round, or it answers but reports standby/off. */
    Off,
    /** The phone has no Wi-Fi or Ethernet, so the projector can't be on its network. */
    NoNetwork,
    /** Power On was pressed and the projector hasn't reported power on yet. */
    Waking,
    /** Power On came to nothing: nothing answered, or it never reported power on in time. */
    WakeFailed,
    /** The projector wants its AWOL Link security code and VMote has none. */
    CodeNeeded,
    /** The projector rejected the security code VMote has. */
    CodeWrong,
    /** The projector is there but another device or app holds its one session (ProjectorBusyException). */
    Busy;

    /** Whether a key press (other than Power On) should be held back instead of sent. */
    val blocksPresses: Boolean
        get() = this != Unknown && this != On
}

/** How the latest status poll round went: none yet, got out (so the projector answered), or not. */
enum class PollOutcome { NONE, SUCCEEDED, FAILED }

/** How Power On is going. */
enum class WakeStatus {
    /** Sending, or sent and waiting for the projector to report power on. */
    WAKING,
    /** Every attempt to send it failed: nothing answered. */
    NO_ANSWER,
}

/**
 * Power On's progress since it was pressed at [pressedAtMs] (elapsed-realtime milliseconds).
 * [inFlight]: its sending (retries, address search, last send) is still running.
 */
data class Wake(val status: WakeStatus, val pressedAtMs: Long, val inFlight: Boolean = false)

/**
 * Whether Power On is still in progress (not yet reported on: a POWR=1 clears [wake]): its
 * sending is still running, or it was pressed less than [WAKE_DISPLAY_WINDOW_MS] ago. Once both
 * are over it's over whatever its status says, so a send that went through but never produced
 * POWR=1 can't block anything for good — and "Couldn't wake projector" can't appear while a retry or
 * the address search might still get the command through.
 */
fun wakeInProgress(wake: Wake?, nowMs: Long): Boolean =
    wake != null && (wake.inFlight || nowMs - wake.pressedAtMs < WAKE_DISPLAY_WINDOW_MS)

/**
 * How long Power On keeps trying to get its command through, alternating the saved address with
 * an address search (see wakeRounds). Past the old 15 s, because a projector was seen to take
 * longer than that to come up (and with "Network IP Control Port" on, the network-only wake
 * sleeps again unless a power command follows). Usually over around the end of the display
 * window; when it runs longer, the banner waits for it (see [Wake.inFlight]).
 */
const val POWER_ON_RETRY_WINDOW_MS = 22_000L

/**
 * How long after Power On the app shows Waking at least, before giving up (and never while its
 * sending is still running): the command can get out late, and warming up takes a while after
 * that. The only place a failed wake is reported.
 */
const val WAKE_DISPLAY_WINDOW_MS = 30_000L

/** POWR replies that mean "not on" (0 = standby, 2 = off); anything else doesn't lock the keys. */
private val POWER_NOT_ON = setOf("0", "2")
private const val POWER_ON = "1"

/** Why the projector won't take commands although it answers: its AWOL Link security code. */
enum class CodeProblem { NEEDED, WRONG }

/** How a send to the projector went, as far as its security code is concerned. */
enum class SendOutcome {
    /** It went out: the projector took it, so any code it wanted was accepted. */
    GOT_THROUGH,
    /** It answered and asked for a code VMote doesn't have. */
    CODE_NEEDED,
    /** It answered and rejected VMote's code. */
    CODE_WRONG,
    /** Nothing answered at all (no connection, or one the projector hung up on). */
    NOTHING_ANSWERED,
    /** Let in but never greeted: another device holds the projector's session. */
    BUSY,
}

/**
 * The security code problem once a send has gone as [outcome], whatever it was before
 * ([previous]): only the latest send says what the projector wants. Nothing answering clears it
 * too — nothing is asking for a code right now, and a problem kept while the projector is off the
 * network would keep availability at CodeNeeded/CodeWrong and Power asking for the code instead
 * of waking it. If it still wants one when it's back, the next send says so again.
 */
fun codeProblemAfterSend(previous: CodeProblem?, outcome: SendOutcome): CodeProblem? = when (outcome) {
    // Busy: it never got as far as asking for a code.
    SendOutcome.GOT_THROUGH, SendOutcome.NOTHING_ANSWERED, SendOutcome.BUSY -> null
    SendOutcome.CODE_NEEDED -> CodeProblem.NEEDED
    SendOutcome.CODE_WRONG -> CodeProblem.WRONG
}

/**
 * The projector's availability from: whether the phone is on a local network, how the last poll
 * round went, the latest still-fresh POWR reading (null if none), Power On's progress ([wake],
 * null if not pressed since connecting), the time now ([nowMs], same clock as the press), and
 * whether the projector answered but wants or rejected a security code ([code]), and whether the
 * latest send found it [busy] with another device.
 *
 * No network wins. A security code problem wins over everything but no network: the projector is
 * answering, so it is neither off nor unreachable. Busy comes next, for the same reason: it let
 * the connection in, so it's on and at this address, whatever a wake or the polls made of it. After Power On, a power reading of 1 is On
 * straight away; otherwise it's Waking for [WAKE_DISPLAY_WINDOW_MS] after the press, and for as
 * long as the sending still runs, whatever it did (standby replies are expected while it warms
 * up, and a slow projector can wake after the sends gave up). Only then WakeFailed, which stays
 * until the projector answers and isn't reporting standby. Otherwise a failed round means Off
 * even if a power reading hasn't aged out yet.
 */
fun projectorAvailability(
    onLocalNetwork: Boolean,
    lastPoll: PollOutcome,
    power: String?,
    wake: Wake?,
    nowMs: Long,
    code: CodeProblem? = null,
    busy: Boolean = false,
): ProjectorAvailability {
    if (!onLocalNetwork) return ProjectorAvailability.NoNetwork
    when (code) {
        CodeProblem.NEEDED -> return ProjectorAvailability.CodeNeeded
        CodeProblem.WRONG -> return ProjectorAvailability.CodeWrong
        null -> Unit
    }
    if (busy) return ProjectorAvailability.Busy
    val reportsNotOn = power in POWER_NOT_ON
    val answeredOn = lastPoll != PollOutcome.FAILED &&
        (lastPoll == PollOutcome.SUCCEEDED || power != null) && !reportsNotOn
    if (wake != null) {
        // Reported on: that's the answer, however Power On's sending went.
        if (power == POWER_ON) return ProjectorAvailability.On
        // Inside the window it's Waking whatever the sending did: a slow projector can still
        // wake after Power On gave up, and the banner is the only failure report.
        if (wakeInProgress(wake, nowMs)) return ProjectorAvailability.Waking
        // Answering and not saying it's off is On even after a failed wake: it was turned on
        // some other way (e.g. its own remote).
        if (answeredOn) return ProjectorAvailability.On
        return ProjectorAvailability.WakeFailed
    }
    return when {
        lastPoll == PollOutcome.FAILED -> ProjectorAvailability.Off
        answeredOn -> ProjectorAvailability.On
        reportsNotOn -> ProjectorAvailability.Off
        else -> ProjectorAvailability.Unknown
    }
}
/** What to do about a poll round once it can be judged; see [pollRoundVerdict]. */
enum class RoundVerdict {
    /** The projector replied after the round's first send. */
    SUCCEEDED,
    /** Nothing there: the send failed (no connect or greeting), or a session opened for this
     *  round answered nothing. */
    FAILED,
    /** Unanswered on a reused session: dead (no FIN/RST, writes land in the kernel buffer) or
     *  just slow. Drop the session and let the next round's reconnect decide. */
    RECONNECT,
}

/**
 * How a poll round went, decided by replies, not writes. [wroteAtMs] is when the round's first
 * send started (null if it failed), [freshSession] whether that send opened (and was greeted
 * on) a new session, [lastReplyAtMs] when the projector last replied to anything. Null: not
 * decided yet, still inside the reply timeout.
 *
 * A greeting alone is only "not failed", never SUCCEEDED: it makes an unanswered round final
 * (FAILED) instead of worth a reconnect, so a projector that accepts connections but never
 * answers still ends up Off one round later. A slow reply (e.g. while it negotiates HDMI) costs
 * a reconnect, not Off; a projector that has truly gone is Off once the reconnect fails, about
 * reply timeout + connect timeout (~4.5 s) after its last unanswered send.
 */
fun pollRoundVerdict(
    wroteAtMs: Long?,
    freshSession: Boolean,
    lastReplyAtMs: Long?,
    nowMs: Long,
    replyTimeoutMs: Long = REPLY_TIMEOUT_MS,
): RoundVerdict? = when {
    wroteAtMs == null -> RoundVerdict.FAILED
    lastReplyAtMs != null && lastReplyAtMs >= wroteAtMs -> RoundVerdict.SUCCEEDED
    nowMs - wroteAtMs < replyTimeoutMs -> null
    freshSession -> RoundVerdict.FAILED
    else -> RoundVerdict.RECONNECT
}
