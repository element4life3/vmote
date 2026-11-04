package com.mkonieczki.valerionremote.net

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

// Decisions the redesigned tabs make from the projector's replies. Kept free of Android and
// Compose so they can be unit-tested; see
// docs/superpowers/specs/2026-09-23-rubber-remote-redesign-design.md.

/** "%3PICT Dolby Vision Dark" -> "PICT", the name the projector's replies are keyed by. */
val AwolCommand.commandName: String
    get() = code.drop(2).substringBefore(' ')

/** "%3PICT Dolby Vision Dark" -> "Dolby Vision Dark"; "" for a command without one. */
val AwolCommand.parameter: String
    get() = code.substringAfter(' ', missingDelimiterValue = "")

/** The query that reads back what this command sets: "%1INPT 31" -> "%1INPT ?". */
val AwolCommand.query: AwolCommand
    get() = AwolCommand("${code.take(2)}$commandName ?", "$label status")

// Some Visionmaster Max units (an Italian tester's, same firmware as the user's) call the SDR
// "Theater" mode "Cinema": they report it and accept only that name ("%3PICT Theater" -> ERR2).
// Their HDR mode is still "HDR Theater".
private const val THEATER = "Theater"
const val CINEMA = "Cinema"

/** True when the projector's current setting (per [readings]) is what [command] sets. */
fun isActive(command: AwolCommand, readings: Map<String, String>): Boolean {
    val parameter = command.parameter
    if (parameter.isEmpty() || parameter == "?") return false
    val reading = readings[command.commandName]
    return reading == parameter || (command.commandName == "PICT" && parameter == THEATER && reading == CINEMA)
}

/** [command], with the SDR Theater mode renamed to "Cinema" for a projector that [usesCinema]. */
fun withPictureModeName(command: AwolCommand, usesCinema: Boolean): AwolCommand =
    if (usesCinema && command.commandName == "PICT" && command.parameter == THEATER) {
        AwolCommand("%3PICT $CINEMA", command.label)
    } else {
        command
    }

/** Whether [command] is the SDR Theater mode under its sheet name (what a "Cinema" projector refuses). */
fun isTheaterByItsSheetName(command: AwolCommand): Boolean = command.commandName == "PICT" && command.parameter == THEATER

enum class PictureGroup(val label: String, val modes: List<AwolCommand>) {
    SDR("SDR", AwolCommands.PICTURE_MODES_SDR),
    HDR("HDR", AwolCommands.PICTURE_MODES_HDR),
    HDR10_PLUS("HDR10+", AwolCommands.PICTURE_MODES_HDR10_PLUS),
    DOLBY_VISION("Dolby Vision", AwolCommands.PICTURE_MODES_DOLBY_VISION),
}

// %3SINF is "<video> <audio> <depth> <colour format> <HDR format> <colour primaries>"; in AWOL's
// code table (docs/protocol/awol-link-sinf-codes.csv) HDR format 4 is Dolby Vision.
private const val HDR_FORMAT_FIELD = 4
private const val HDR_FORMAT_DOLBY_VISION = "4"

/**
 * Which picture-mode group is playing, from the %3PICT reading's name, falling back to the
 * %3SINF HDR field when the name doesn't say; null when neither does.
 */
fun pictureGroupOf(pictureMode: String?, signalInfo: String?): PictureGroup? {
    if (pictureMode != null) {
        when {
            pictureMode.startsWith("Dolby Vision ") -> return PictureGroup.DOLBY_VISION
            // Before "HDR ": "HDR10+ Game" must not read as HDR.
            pictureMode.startsWith("HDR10+ ") -> return PictureGroup.HDR10_PLUS
            pictureMode.startsWith("HDR ") || pictureMode == "IMAX Mode" -> return PictureGroup.HDR
            AwolCommands.PICTURE_MODES_SDR.any { it.parameter == pictureMode } || pictureMode == CINEMA -> return PictureGroup.SDR
        }
    }
    val hdrFormat = signalInfo?.trim()?.split(" ")?.getOrNull(HDR_FORMAT_FIELD)
    return if (hdrFormat == HDR_FORMAT_DOLBY_VISION) PictureGroup.DOLBY_VISION else null
}

// %1AVMT's "muted" reply (20 is unmuted). Verified on a Visionmaster Max, including mutes made with
// the projector's own remote.
private const val MUTED = "21"

/**
 * Whether the Sound key shows muted: the state a tap just asked for ([pending], until the
 * projector confirms it or a while passes), else the projector's %1AVMT reading. With no
 * reading yet it shows sound on, so a tap mutes, as the old rocker's top half did.
 */
fun shownMuted(reading: String?, pending: Boolean?): Boolean = pending ?: (reading == MUTED)

/** What a tap on the Sound key sends: the opposite of what it shows. */
fun muteToggle(shownMuted: Boolean): AwolCommand = if (shownMuted) AwolCommands.MUTE_OFF else AwolCommands.MUTE_ON

/**
 * What to send after a mute tap once the projector answers %1AVMT again ([readingAfter]): one
 * volume-up step when an unmute didn't take, else nothing. On a Visionmaster Max volume 0 reads as
 * muted and %1AVMT 20 answers OK but has no level to restore; a volume-up step unmutes it, as the
 * projector's own remote does (measured 2026-11-04). Sent once only, never after a mute.
 */
fun unmuteFollowUp(sent: AwolCommand, readingAfter: String?): AwolCommand? =
    AwolCommands.VOLUME_UP.takeIf { sent == AwolCommands.MUTE_OFF && readingAfter == MUTED }

const val LASER_LUMINANCE_MAX = 10

/**
 * The level one press of − ([delta] -1) or + (+1) should set, or null when there is nothing to
 * send: no trustworthy reading, or already at the end of the range.
 */
fun steppedLuminance(current: String?, delta: Int): Int? {
    val level = current?.toIntOrNull() ?: return null
    val next = (level + delta).coerceIn(0, LASER_LUMINANCE_MAX)
    return next.takeIf { it != level }
}

/** A value the projector reported, and when it arrived (elapsed-realtime milliseconds). */
data class Reading(val value: String, val receivedAtMs: Long)

/** Older than this, a reading is treated as unknown, so no key shows a setting that may have changed. */
const val READING_MAX_AGE_MS = 10_000L

/** Drops readings older than [maxAgeMs], except those named in [keep]. */
fun pruneStale(
    readings: Map<String, Reading>,
    nowMs: Long,
    maxAgeMs: Long = READING_MAX_AGE_MS,
    keep: Set<String> = emptySet(),
): Map<String, Reading> = readings.filter { (name, reading) ->
    name in keep || nowMs - reading.receivedAtMs <= maxAgeMs
}

/** What the app sent, so a reply can be told apart: a background query's error is silent. */
enum class SentKind { QUERY, SETTING }

/**
 * How long a send waits for its reply before it is forgotten. Replies on the LAN take
 * milliseconds and the projector answers within about a second; a send still unanswered after
 * this was never going to be (Standby mid-query, a dropped session, an unparseable reply), and
 * left in the queue it would take the next reply of its name, and every one after.
 */
const val REPLY_TIMEOUT_MS = 3_000L

/**
 * Outstanding sends per command name, oldest first. Replies on the one session come back in
 * send order, so each reply belongs to the oldest outstanding send of its name that is still
 * young enough to be answered (see [REPLY_TIMEOUT_MS]). [now] is a monotonic clock in ms.
 *
 * A send is registered with [sent] before it is sent, so the queue is in send order, and
 * stamped with [written] once it has actually gone out. Its age counts from that stamp: a send
 * can wait longer than the timeout before it is written (address recovery, or queued behind a
 * slow session open), and must not look stale when its reply then arrives. An unstamped send is
 * never dropped for its age; if its write fails, [unsent] removes it.
 */
class ReplyRouter(private val now: () -> Long = ::monotonicMillis) {
    /** [writtenAtMs] is null until the send has been written ("not yet written"). */
    private class Sent(val kind: SentKind, var writtenAtMs: Long? = null)

    private val outstanding = mutableMapOf<String, ArrayDeque<Sent>>()

    // Socket threads and the UI both call in.
    private val lock = SynchronizedObject()

    /** About to send: registers it, unstamped. */
    fun sent(commandName: String, kind: SentKind) = synchronized(lock) {
        outstanding.getOrPut(commandName) { ArrayDeque() }.addLast(Sent(kind))
    }

    /** The send has gone out: stamps the oldest unstamped send of that kind. No-op if none. */
    fun written(commandName: String, kind: SentKind) = synchronized(lock) {
        outstanding[commandName]?.firstOrNull { it.kind == kind && it.writtenAtMs == null }
            ?.writtenAtMs = now()
    }

    /** The send never reached the projector: forget the newest outstanding send of that kind. */
    fun unsent(commandName: String, kind: SentKind): Unit = synchronized(lock) {
        val queue = outstanding[commandName] ?: return
        val index = queue.indexOfLast { it.kind == kind }
        if (index >= 0) queue.removeAt(index)
        if (queue.isEmpty()) outstanding.remove(commandName)
    }

    /** Which send this reply answers, or null if the app wasn't expecting one. */
    fun reply(commandName: String): SentKind? = synchronized(lock) {
        val queue = outstanding[commandName] ?: return null
        val nowMs = now()
        while (queue.isNotEmpty() && queue.first().isStale(nowMs)) queue.removeFirst()
        val kind = queue.removeFirstOrNull()?.kind
        if (queue.isEmpty()) outstanding.remove(commandName)
        kind
    }

    fun clear() = synchronized(lock) { outstanding.clear() }

    private fun Sent.isStale(nowMs: Long): Boolean {
        val at = writtenAtMs ?: return false
        return nowMs - at > REPLY_TIMEOUT_MS
    }
}

/** What the app does with one reply from the projector. */
sealed interface ReplyEffect {
    /** A reading of [command]'s current value. */
    data class Store(val command: String, val value: String) : ReplyEffect

    /** A background query's error: the reading is unknown now, and that's all. Silent. */
    data class Forget(val command: String) : ReplyEffect

    /** An error the user should see: their command failed, or nothing was expecting it. */
    data class ShowError(val message: String) : ReplyEffect

    /** Not shown yet: read [command] again and decide then (see pictureRecheckMessage). */
    data class Recheck(val command: String) : ReplyEffect

    /** "OK" acknowledgements and lines that didn't parse. */
    data object Ignore : ReplyEffect
}

/** Shown when a picture mode answered ERR4 and the read-back shows it really didn't switch. */
const val PICTURE_MODE_NOT_SWITCHED_MESSAGE = "The projector couldn't switch to that picture mode."

/** How long after an ERR4 to read the picture mode back, so the switch has settled. */
const val PICTURE_RECHECK_DELAY_MS = 1_000L

/** After an ERR4 for [sent], the message for the read-back [reading]: null when it switched (or nothing was sent). */
fun pictureRecheckMessage(sent: String?, reading: String): String? =
    if (sent == null || reading.trim() == sent) null else PICTURE_MODE_NOT_SWITCHED_MESSAGE

/** Shown when the projector refuses a color temperature (a firmware bug with other menu languages). */
const val COLOR_TEMPERATURE_LANGUAGE_MESSAGE = "Warm 1 and Warm 2 only work with the projector's menu language set to English (US)"

/**
 * What to do with [response], given which send it [answered] (see [ReplyRouter.reply]). A
 * background query's error (e.g. ERR3 for a setting that isn't available right now) just means
 * "unknown" and stays silent; a set command's error, or one nothing was expecting, is shown.
 */
fun replyEffect(response: AwolResponse, answered: SentKind?): ReplyEffect = when (response) {
    is AwolResponse.Error ->
        if (answered == SentKind.QUERY) {
            ReplyEffect.Forget(response.command)
        } else if (response.command == "ASPR" && response.code == "ERR3") {
            // The projector says "not available" when no HDMI source is playing (see AspectRatio.kt).
            ReplyEffect.ShowError(ASPECT_RATIO_LOCKED_MESSAGE)
        } else if (response.command == "PICT" && response.code == "ERR4" && answered == SentKind.SETTING) {
            // Only for an ERR4 that answered a setting; an unsolicited one is judged against nothing.
            // Some switches that work answer ERR4 anyway (every one on the Max's Home screen,
            // 2026-10-10; Filmmaker in HDR and Sports on a Plus): read the mode back first.
            ReplyEffect.Recheck(response.command)
        } else if (response.command == "PICT" && response.code == "ERR2") {
            // A mode the projector won't take for what's playing (see PictureModeLocks.kt).
            ReplyEffect.ShowError(PICTURE_MODE_REFUSED_MESSAGE)
        } else if (response.command == "CLTP" && response.code == "ERR2") {
            // Color temperature works in every format (see AdvancedLocks.kt); the projector only
            // refuses Warm 1 and Warm 2, when its menu isn't in English (US). AWOL confirmed it
            // (2026-10-09): AWOL Link is built on English.
            ReplyEffect.ShowError(COLOR_TEMPERATURE_LANGUAGE_MESSAGE)
        } else {
            ReplyEffect.ShowError("${response.command}: ${response.message}")
        }
    // "OK" acknowledges a set command; it isn't a reading of anything.
    is AwolResponse.Success ->
        if (response.value == "OK") ReplyEffect.Ignore else ReplyEffect.Store(response.command, response.value)
    is AwolResponse.Unrecognized -> ReplyEffect.Ignore
}

/**
 * Whether an error reply to [command] (null if unparsed) should be shown. Not a power command's
 * error while Power On is [waking] (e.g. "unavailable" while it warms up): the banner already
 * says what's going on, and a snackbar beside it would contradict it.
 */
fun replyErrorShown(command: String?, waking: Boolean): Boolean = !(waking && command == "POWR")
