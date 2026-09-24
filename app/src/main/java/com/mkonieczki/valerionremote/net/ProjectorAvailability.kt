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
    /** Power On with no MAC saved reached nothing: it needs the MAC to wake from standby. */
    WakeFailedNoMac;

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
    /** No MAC saved, and the plain command reached nothing. */
    NO_MAC,
}

/** Power On's progress since it was pressed at [pressedAtMs] (elapsed-realtime milliseconds). */
data class Wake(val status: WakeStatus, val pressedAtMs: Long)

/**
 * How long after Power On the app shows Waking before giving up. Longer than the 15 s send
 * window: the command can get out late in it, and warming up takes a while after that.
 */
const val WAKE_DISPLAY_WINDOW_MS = 30_000L

/** POWR replies that mean "not on" (0 = standby, 2 = off); anything else doesn't lock the keys. */
private val POWER_NOT_ON = setOf("0", "2")
private const val POWER_ON = "1"

/**
 * The projector's availability from: whether the phone is on a local network, how the last poll
 * round went, the latest still-fresh POWR reading (null if none), Power On's progress ([wake],
 * null if not pressed since connecting) and the time now ([nowMs], same clock as the press).
 *
 * No network wins. While waking, only a power reading of 1 ends it (standby replies are expected
 * while it warms up), until [WAKE_DISPLAY_WINDOW_MS] after the press. A failed wake stays until
 * the projector answers and isn't reporting standby. Otherwise a failed round means Off even if
 * a power reading hasn't aged out yet.
 */
fun projectorAvailability(
    onLocalNetwork: Boolean,
    lastPoll: PollOutcome,
    power: String?,
    wake: Wake?,
    nowMs: Long,
): ProjectorAvailability {
    if (!onLocalNetwork) return ProjectorAvailability.NoNetwork
    val reportsNotOn = power in POWER_NOT_ON
    val answeredOn = lastPoll != PollOutcome.FAILED &&
        (lastPoll == PollOutcome.SUCCEEDED || power != null) && !reportsNotOn
    when (wake?.status) {
        WakeStatus.WAKING -> return when {
            power == POWER_ON -> ProjectorAvailability.On
            nowMs - wake.pressedAtMs >= WAKE_DISPLAY_WINDOW_MS -> ProjectorAvailability.WakeFailed
            else -> ProjectorAvailability.Waking
        }
        // Answering and not saying it's off is On even after a failed wake: it was turned on
        // some other way (e.g. its own remote).
        WakeStatus.NO_ANSWER ->
            return if (answeredOn) ProjectorAvailability.On else ProjectorAvailability.WakeFailed
        WakeStatus.NO_MAC ->
            return if (answeredOn) ProjectorAvailability.On else ProjectorAvailability.WakeFailedNoMac
        null -> Unit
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
