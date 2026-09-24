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
    /** Power On was pressed and the projector hasn't answered yet. */
    Waking,
    /** Power On's wake window ran out with no answer. */
    WakeFailed;

    /** Whether a key press (other than Power On) should be held back instead of sent. */
    val blocksPresses: Boolean
        get() = this != Unknown && this != On
}

/** How the latest status poll round went: none yet, got out (so the projector answered), or not. */
enum class PollOutcome { NONE, SUCCEEDED, FAILED }

/** Where Power On is: not running, waiting for the projector to answer, or given up. */
enum class WakePhase { IDLE, WAKING, FAILED }

/** POWR replies that mean "not on" (0 = standby, 2 = off); anything else doesn't lock the keys. */
private val POWER_NOT_ON = setOf("0", "2")

/**
 * The projector's availability from: whether the phone is on a local network, how the last poll
 * round went, the latest still-fresh POWR reading (null if none), and Power On's [wake] phase.
 * No network wins, then Waking; a failed round means Off even if a power reading hasn't aged out.
 */
fun projectorAvailability(
    onLocalNetwork: Boolean,
    lastPoll: PollOutcome,
    power: String?,
    wake: WakePhase,
): ProjectorAvailability {
    if (!onLocalNetwork) return ProjectorAvailability.NoNetwork
    if (wake == WakePhase.WAKING) return ProjectorAvailability.Waking
    val wakeFailedOr = { fallback: ProjectorAvailability ->
        if (wake == WakePhase.FAILED) ProjectorAvailability.WakeFailed else fallback
    }
    if (lastPoll == PollOutcome.FAILED) return wakeFailedOr(ProjectorAvailability.Off)
    val reportsNotOn = power in POWER_NOT_ON
    val answered = lastPoll == PollOutcome.SUCCEEDED || power != null
    // Answering and not saying it's off is On, even after a failed wake: it was turned on some
    // other way (e.g. its own remote).
    if (answered && !reportsNotOn) return ProjectorAvailability.On
    if (reportsNotOn) return wakeFailedOr(ProjectorAvailability.Off)
    return wakeFailedOr(ProjectorAvailability.Unknown)
}
