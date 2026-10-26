package com.mkonieczki.valerionremote.net
import kotlin.test.Test
import kotlin.test.assertEquals


class VolumePresetsTest {
    @Test
    fun `defaults are five levels from 5 to 25`() {
        assertEquals(listOf(5, 10, 15, 20, 25), DEFAULT_VOLUME_PRESETS)
        assertEquals(5, MAX_VOLUME_PRESETS)
    }

    @Test
    fun `empty boxes are skipped wherever they are`() {
        assertEquals(PresetInput.Valid(listOf(5, 15, 30)), parsePresetBoxes(listOf("5", "", "15", " ", "30")))
        assertEquals(PresetInput.Valid(listOf(20)), parsePresetBoxes(listOf("", "", "", "", "20")))
    }

    @Test
    fun `levels are sorted low to high`() {
        assertEquals(PresetInput.Valid(listOf(5, 10, 40)), parsePresetBoxes(listOf("40", "5", "", "10", "")))
    }

    @Test
    fun `a repeated number is refused - pointing at the second box`() {
        assertEquals(PresetInput.Invalid("10 is already used", badBox = 2), parsePresetBoxes(listOf("5", "10", "10", "", "")))
    }

    @Test
    fun `leading zeros and spaces count as the same number`() {
        assertEquals(PresetInput.Valid(listOf(5, 10)), parsePresetBoxes(listOf(" 05", "10", "", "", "")))
        assertEquals(PresetInput.Invalid("5 is already used", badBox = 1), parsePresetBoxes(listOf("5", "005", "", "", "")))
    }

    @Test
    fun `all boxes empty needs at least one level`() {
        assertEquals(PresetInput.Invalid("Add at least one level", badBox = null), parsePresetBoxes(listOf("", "", "", "", "")))
    }

    @Test
    fun `levels outside 1 to 100 are refused`() {
        assertEquals(PresetInput.Invalid("Levels go from 1 to 100", badBox = 0), parsePresetBoxes(listOf("0", "10", "", "", "")))
        assertEquals(PresetInput.Invalid("Levels go from 1 to 100", badBox = 3), parsePresetBoxes(listOf("5", "10", "15", "101", "")))
        assertEquals(PresetInput.Valid(listOf(1, 100)), parsePresetBoxes(listOf("100", "1", "", "", "")))
    }

    @Test
    fun `encode and decode round-trip`() {
        assertEquals("5,10,15,20,25", encodePresets(DEFAULT_VOLUME_PRESETS))
        assertEquals(listOf(5, 15, 30), decodePresets("5,15,30"))
    }

    @Test
    fun `decode cleans up bad stored text`() {
        assertEquals(DEFAULT_VOLUME_PRESETS, decodePresets(null))
        assertEquals(DEFAULT_VOLUME_PRESETS, decodePresets(""))
        assertEquals(DEFAULT_VOLUME_PRESETS, decodePresets("abc"))
        assertEquals(listOf(5), decodePresets("0,200,5,5"))
        assertEquals(listOf(1, 2, 3, 4, 5), decodePresets("6,5,4,3,2,1"))
    }

    private val levels = listOf(5, 10, 15, 20, 25)

    @Test
    fun `up and down go to the next level`() {
        assertEquals(LevelStep.Send(15), stepLevel(levels, current = 10, up = true))
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = 10, up = false))
    }

    @Test
    fun `between levels up and down go to the neighbors`() {
        assertEquals(LevelStep.Send(15), stepLevel(levels, current = 12, up = true))
        assertEquals(LevelStep.Send(10), stepLevel(levels, current = 12, up = false))
    }

    @Test
    fun `at the ends nothing is sent`() {
        assertEquals(LevelStep.AtTop, stepLevel(levels, current = 25, up = true))
        assertEquals(LevelStep.AtBottom, stepLevel(levels, current = 5, up = false))
    }

    @Test
    fun `readings outside the levels`() {
        assertEquals(LevelStep.AtTop, stepLevel(levels, current = 40, up = true))
        assertEquals(LevelStep.Send(25), stepLevel(levels, current = 40, up = false))
        assertEquals(LevelStep.AtBottom, stepLevel(levels, current = 2, up = false))
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = 2, up = true))
    }

    @Test
    fun `no reading goes to the lowest level whichever key`() {
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = null, up = true))
        assertEquals(LevelStep.Send(5), stepLevel(levels, current = null, up = false))
    }

    @Test
    fun `a single level`() {
        assertEquals(LevelStep.Send(20), stepLevel(listOf(20), current = 3, up = true))
        assertEquals(LevelStep.AtTop, stepLevel(listOf(20), current = 20, up = true))
        assertEquals(LevelStep.AtBottom, stepLevel(listOf(20), current = 20, up = false))
    }

    // Review fix: a VOL press or phone volume key changes the volume without updating the reading,
    // so LEVEL ▼ could step from the old, louder number.
    @Test
    fun `a VOL step makes the volume reading untrustworthy`() {
        assertEquals(true, invalidatesVolumeReading(AwolCommands.VOLUME_UP))
        assertEquals(true, invalidatesVolumeReading(AwolCommands.VOLUME_DOWN))
        assertEquals(false, invalidatesVolumeReading(AwolCommands.volumeSet(10)))
        assertEquals(false, invalidatesVolumeReading(AwolCommands.INPUT_HDMI1))
    }

    // Review fix: the level shown after a press must give way to the projector's next volume
    // answer, matching or not (a refused set reads back the old level), but not to the set's "OK".
    @Test
    fun `any volume answer settles the level just sent - the set's OK doesn't`() {
        assertEquals(true, settlesPendingLevel("VOLM", ReplyEffect.Store("VOLM", "5")))
        assertEquals(true, settlesPendingLevel("VOLM", ReplyEffect.Store("VOLM", "10")))
        assertEquals(true, settlesPendingLevel("VOLM", ReplyEffect.ShowError("VOLM: Invalid parameter")))
        assertEquals(true, settlesPendingLevel("VOLM", ReplyEffect.Forget("VOLM")))
        assertEquals(false, settlesPendingLevel("VOLM", ReplyEffect.Ignore))
        assertEquals(false, settlesPendingLevel("INPT", ReplyEffect.Store("INPT", "31")))
        assertEquals(false, settlesPendingLevel(null, ReplyEffect.Ignore))
    }

    // Receiver detection: with audio going to a receiver, %3VOLM n answers OK but the reading stays
    // put (measured 2026-10-08: sent 5, read back 18). Only the read-back after the set's OK counts:
    // a poll answer already on its way may carry the old level.
    @Test
    fun `a read-back that matches the level sent means the speakers took it`() {
        val afterOk = levelCheckAfter(LevelCheck(sent = 5), ReplyEffect.Ignore, nowMs = 100L)
        assertEquals(LevelCheckResult(check = null, receiver = false), checkReadBack(afterOk, ReplyEffect.Store("VOLM", "5"), nowMs = 2_000L))
    }

    @Test
    fun `a read-back that didn't change to the level sent means a receiver`() {
        val afterOk = levelCheckAfter(LevelCheck(sent = 5), ReplyEffect.Ignore, nowMs = 100L)
        assertEquals(LevelCheckResult(check = null, receiver = true), checkReadBack(afterOk, ReplyEffect.Store("VOLM", "18"), nowMs = 2_000L))
    }

    @Test
    fun `a reading before the set's OK is an old poll answer and isn't judged`() {
        val check = LevelCheck(sent = 5)
        assertEquals(LevelCheckResult(check = check, receiver = false), checkReadBack(check, ReplyEffect.Store("VOLM", "18"), nowMs = 2_000L))
    }

    @Test
    fun `an error ends the check without blaming a receiver`() {
        val afterOk = levelCheckAfter(LevelCheck(sent = 5), ReplyEffect.Ignore, nowMs = 100L)
        assertEquals(LevelCheckResult(check = null, receiver = false), checkReadBack(afterOk, ReplyEffect.ShowError("VOLM: Invalid parameter"), nowMs = 2_000L))
        assertEquals(LevelCheckResult(check = null, receiver = false), checkReadBack(afterOk, ReplyEffect.Forget("VOLM"), nowMs = 2_000L))
        assertEquals(LevelCheckResult(check = null, receiver = false), checkReadBack(null, ReplyEffect.Store("VOLM", "18"), nowMs = 2_000L))
    }

    // With a receiver, a %3VOLM ? right behind the set echoes the level sent (measured 2026-10-09:
    // sent 15, read 15 at 0.15 s and 0.36 s, the real 17 from 0.57 s), so an early reading proves nothing.
    @Test
    fun `a reading in the echo window isn't judged`() {
        val afterOk = levelCheckAfter(LevelCheck(sent = 15, sentAtMs = 1_000L), ReplyEffect.Ignore, nowMs = 1_080L)
        assertEquals(
            LevelCheckResult(check = afterOk, receiver = false),
            checkReadBack(afterOk, ReplyEffect.Store("VOLM", "15"), nowMs = 1_360L),
        )
        assertEquals(
            LevelCheckResult(check = null, receiver = true),
            checkReadBack(afterOk, ReplyEffect.Store("VOLM", "17"), nowMs = 1_000L + ECHO_WINDOW_MS),
        )
    }

    @Test
    fun `a level's read-back waits out the echo window - other settings' don't`() {
        assertEquals(ECHO_WINDOW_MS, readBackDelayMs(AwolCommands.volumeSet(15)))
        assertEquals(0L, readBackDelayMs(AwolCommands.COLOR_TEMPERATURE_OPTIONS.first()))
    }

    @Test
    fun `the receiver lock clears once the volume reading changes`() {
        assertEquals(false, receiverLockClears(lockedReading = "18", reading = "18"))
        assertEquals(true, receiverLockClears(lockedReading = "18", reading = "3"))
        assertEquals(false, receiverLockClears(lockedReading = null, reading = "3"))
    }

    // Taps faster than the projector's answer (up to ~0.8 s measured) each sent a level before the
    // first read-back could reveal a receiver; the next press waits for that answer instead.
    @Test
    fun `a press waits for the last level's answer - but not forever`() {
        val check = LevelCheck(sent = 15, sentAtMs = 1_000L)
        assertEquals(true, levelPressBlocked(check, nowMs = 1_400L))
        assertEquals(true, levelPressBlocked(check.copy(okSeen = true), nowMs = 3_900L))
        assertEquals(false, levelPressBlocked(check, nowMs = 1_000L + READBACK_WAIT_MS))
        assertEquals(false, levelPressBlocked(null, nowMs = 1_400L))
    }
}
