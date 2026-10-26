package com.mkonieczki.valerionremote.net

// Volume presets for the projector's built-in speakers (see the 2026-10-08 volume presets spec).
// Measured on a VisionMaster Max: with the speakers, %3VOLM n sets the volume to n and %3VOLM ?
// reads it back; with audio going to a receiver, %3VOLM n only steps the receiver down. VMote can't
// tell the two apart, so presets are an opt-in setting for speaker owners.

val DEFAULT_VOLUME_PRESETS = listOf(5, 10, 15, 20, 25)
const val MAX_VOLUME_PRESETS = 5
private val LEVEL_RANGE = 1..100

const val HIGHEST_LEVEL_MESSAGE = "Already at the highest level"
const val LOWEST_LEVEL_MESSAGE = "Already at the lowest level"

/** The edit drawer's five boxes read as levels, or the first problem and which box (0-4) has it. */
sealed interface PresetInput {
    data class Valid(val levels: List<Int>) : PresetInput
    data class Invalid(val message: String, val badBox: Int?) : PresetInput
}

/** Reads the boxes: empty ones skipped wherever they are, then sorted low to high. */
fun parsePresetBoxes(boxes: List<String>): PresetInput {
    val seen = mutableSetOf<Int>()
    for ((index, box) in boxes.withIndex()) {
        val text = box.trim()
        if (text.isEmpty()) continue
        val level = text.toIntOrNull()
        if (level == null || level !in LEVEL_RANGE) return PresetInput.Invalid("Levels go from 1 to 100", index)
        if (!seen.add(level)) return PresetInput.Invalid("$level is already used", index)
    }
    if (seen.isEmpty()) return PresetInput.Invalid("Add at least one level", null)
    return PresetInput.Valid(seen.sorted())
}

fun encodePresets(levels: List<Int>): String = levels.joinToString(",")

/** The stored levels, cleaned up (in range, no repeats, sorted, at most five); the defaults if none survive. */
fun decodePresets(text: String?): List<Int> {
    val levels = text.orEmpty().split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in LEVEL_RANGE }
        .distinct()
        .sorted()
        .take(MAX_VOLUME_PRESETS)
    return levels.ifEmpty { DEFAULT_VOLUME_PRESETS }
}

/** What a LEVEL press does. */
sealed interface LevelStep {
    data class Send(val level: Int) : LevelStep
    data object AtTop : LevelStep
    data object AtBottom : LevelStep
}

/**
 * The level for ▲ ([up]) or ▼ from [current] (the projector's reading), given [levels] sorted and
 * non-empty. With no reading, either key goes to the lowest level, the quietest choice.
 */
fun stepLevel(levels: List<Int>, current: Int?, up: Boolean): LevelStep {
    if (current == null) return LevelStep.Send(levels.first())
    return if (up) {
        levels.firstOrNull { it > current }?.let { LevelStep.Send(it) } ?: LevelStep.AtTop
    } else {
        levels.lastOrNull { it < current }?.let { LevelStep.Send(it) } ?: LevelStep.AtBottom
    }
}

private const val VOLUME_READING = "VOLM"

/**
 * Whether sending [command] changes the volume without the %3VOLM reading following: a VOL step
 * (%2SVOL, on screen or the phone's volume keys). The reading is dropped then, so LEVEL never steps
 * from an old, louder number (it shows "—" and goes to the lowest level until the next reading).
 */
fun invalidatesVolumeReading(command: AwolCommand): Boolean = command.commandName == "SVOL"

/**
 * Whether a reply to [command] (null if unparsed) with [effect] settles the level LEVEL just sent:
 * any volume answer does, matching or not (a refused set reads back the old level), except the
 * set's own "OK" ([ReplyEffect.Ignore]), which says nothing about the level.
 */
fun settlesPendingLevel(command: String?, effect: ReplyEffect): Boolean =
    command == VOLUME_READING && effect != ReplyEffect.Ignore

// Receiver detection (measured 2026-10-08): with the built-in speakers, the read-back after
// %3VOLM n is n; with audio going to a receiver the set answers OK but the reading doesn't move
// (sent 5, read 18). VMote can only tell after one press, which still steps the receiver down.

const val RECEIVER_MESSAGE =
    "Volume levels only work with the projector's built-in speakers. It looks like your sound goes to a receiver or soundbar."

/**
 * A LEVEL set awaiting its read-back: [sent], whether the set's own OK has come ([okSeen]), and when
 * it went out ([sentAtMs], elapsed-realtime ms).
 */
data class LevelCheck(val sent: Int, val okSeen: Boolean = false, val sentAtMs: Long = 0L)

/** The longest a LEVEL press waits for the previous level's answer before going ahead anyway. */
const val READBACK_WAIT_MS = 3_000L

/**
 * Whether a LEVEL press must wait: the previous level hasn't been answered yet (the projector took up
 * to ~0.8 s after its read-back, which waits out [ECHO_WINDOW_MS]), so a receiver could still be revealed. Without this, quick taps each stepped a receiver
 * down before the first answer arrived.
 */
fun levelPressBlocked(check: LevelCheck?, nowMs: Long): Boolean =
    check != null && nowMs - check.sentAtMs < READBACK_WAIT_MS

data class LevelCheckResult(val check: LevelCheck?, val receiver: Boolean)

// With a receiver, a %3VOLM ? right behind the set echoes the level sent before the real reading
// returns (measured 2026-10-09: sent 15, read 15 at 0.15 s and 0.36 s, the real 17 from 0.57 s).
// Judging that echo let quick LEVEL taps step a receiver down to the lowest level.

/** How long after a LEVEL set a reading may still be the projector echoing it. */
const val ECHO_WINDOW_MS = 1_000L

/** How long to wait before reading [setting] back: a level's read-back must land after the echo window. */
fun readBackDelayMs(setting: AwolCommand): Long =
    if (setting.commandName == VOLUME_READING) ECHO_WINDOW_MS else 0L

/**
 * Feeds a volume reply's [effect], arriving at [nowMs] (elapsed-realtime ms), to [check]. Only a
 * reading after the set's OK and past the echo window is its read-back (a poll answer already on
 * its way may carry the old level; an early one may echo the new); one that isn't the level sent
 * means a receiver. An error ends the check without blaming one.
 */
fun checkReadBack(check: LevelCheck?, effect: ReplyEffect, nowMs: Long): LevelCheckResult = when {
    check == null -> LevelCheckResult(null, receiver = false)
    effect == ReplyEffect.Ignore -> LevelCheckResult(check.copy(okSeen = true), receiver = false)
    effect is ReplyEffect.Store && (!check.okSeen || nowMs - check.sentAtMs < ECHO_WINDOW_MS) ->
        LevelCheckResult(check, receiver = false)
    effect is ReplyEffect.Store -> {
        val level = effect.value.trim().toIntOrNull()
        LevelCheckResult(null, receiver = level != null && level != check.sent)
    }
    else -> LevelCheckResult(null, receiver = false)
}

/** [check] after [effect], when only the check matters. */
fun levelCheckAfter(check: LevelCheck?, effect: ReplyEffect, nowMs: Long): LevelCheck? =
    checkReadBack(check, effect, nowMs).check

/**
 * Whether a receiver lock taken at [lockedReading] ends with the volume [reading]: it does once the
 * reading changes (each output keeps its own level, so switching to the speakers shows up).
 */
fun receiverLockClears(lockedReading: String?, reading: String?): Boolean =
    lockedReading != null && reading != null && reading != lockedReading
