package com.mkonieczki.valerionremote.net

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

/** True when the projector's current setting (per [readings]) is what [command] sets. */
fun isActive(command: AwolCommand, readings: Map<String, String>): Boolean {
    val parameter = command.parameter
    if (parameter.isEmpty() || parameter == "?") return false
    return readings[command.commandName] == parameter
}

enum class PictureGroup(val label: String, val modes: List<AwolCommand>) {
    SDR("SDR", AwolCommands.PICTURE_MODES_SDR),
    HDR("HDR", AwolCommands.PICTURE_MODES_HDR),
    HDR10_PLUS("HDR10+", AwolCommands.PICTURE_MODES_HDR10_PLUS),
    DOLBY_VISION("Dolby Vision", AwolCommands.PICTURE_MODES_DOLBY_VISION),
}

// %3SINF is "<video> <audio> <depth> <colour format> <HDR format> <colour space>". The vendor
// sheet gives no code table; only 4 = Dolby Vision has been observed (2026-09-23).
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
            AwolCommands.PICTURE_MODES_SDR.any { it.parameter == pictureMode } -> return PictureGroup.SDR
        }
    }
    val hdrFormat = signalInfo?.trim()?.split(" ")?.getOrNull(HDR_FORMAT_FIELD)
    return if (hdrFormat == HDR_FORMAT_DOLBY_VISION) PictureGroup.DOLBY_VISION else null
}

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

fun pruneStale(
    readings: Map<String, Reading>,
    nowMs: Long,
    maxAgeMs: Long = READING_MAX_AGE_MS,
): Map<String, Reading> = readings.filterValues { nowMs - it.receivedAtMs <= maxAgeMs }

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
 */
class ReplyRouter(private val now: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private class Sent(val kind: SentKind, val atMs: Long)

    private val outstanding = mutableMapOf<String, ArrayDeque<Sent>>()

    @Synchronized
    fun sent(commandName: String, kind: SentKind) {
        outstanding.getOrPut(commandName) { ArrayDeque() }.addLast(Sent(kind, now()))
    }

    /** The send never reached the projector: forget the newest outstanding send of that kind. */
    @Synchronized
    fun unsent(commandName: String, kind: SentKind) {
        val queue = outstanding[commandName] ?: return
        val index = queue.indexOfLast { it.kind == kind }
        if (index >= 0) queue.removeAt(index)
        if (queue.isEmpty()) outstanding.remove(commandName)
    }

    /** Which send this reply answers, or null if the app wasn't expecting one. */
    @Synchronized
    fun reply(commandName: String): SentKind? {
        val queue = outstanding[commandName] ?: return null
        val nowMs = now()
        while (queue.isNotEmpty() && nowMs - queue.first().atMs > REPLY_TIMEOUT_MS) queue.removeFirst()
        val kind = queue.removeFirstOrNull()?.kind
        if (queue.isEmpty()) outstanding.remove(commandName)
        return kind
    }

    @Synchronized
    fun clear() = outstanding.clear()
}
