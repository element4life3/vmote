package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KeyRepeaterTest {

    @Test
    fun `a tap sends exactly one press`() = runTest {
        val sent = mutableListOf<AwolCommand>()
        val repeater = KeyRepeater(backgroundScope, { sent += it; true }, startDelayMs = 400, everyMs = 150)
        repeater.press(AwolCommands.VOLUME_UP)
        runCurrent()
        advanceTimeBy(100)
        repeater.release()
        advanceUntilIdle()
        assertEquals(listOf(AwolCommands.VOLUME_UP), sent)
    }

    @Test
    fun `holding sends once, waits, then repeats until released`() = runTest {
        val at = mutableListOf<Long>()
        val repeater = KeyRepeater(backgroundScope, { at += currentTime; true }, startDelayMs = 400, everyMs = 150)
        repeater.press(AwolCommands.NAV_RIGHT)
        runCurrent()
        advanceTimeBy(1_000)
        repeater.release()
        advanceUntilIdle()
        assertEquals(listOf(0L, 400L, 550L, 700L, 850L), at)
    }

    @Test
    fun `a slow projector is never queued up behind - the next press waits for the last`() = runTest {
        val at = mutableListOf<Long>()
        val repeater = KeyRepeater(backgroundScope, { at += currentTime; delay(300); true }, startDelayMs = 400, everyMs = 150)
        repeater.press(AwolCommands.VOLUME_DOWN)
        runCurrent()
        advanceTimeBy(1_000)
        repeater.release()
        advanceUntilIdle()
        // 0 (done 300), wait 400 -> 700 (done 1000); released at 1000, so nothing more is sent.
        assertEquals(listOf(0L, 700L), at)
    }

    @Test
    fun `a press that fails stops the repeat`() = runTest {
        var count = 0
        val repeater = KeyRepeater(backgroundScope, { count++; false }, startDelayMs = 400, everyMs = 150)
        repeater.press(AwolCommands.VOLUME_UP)
        runCurrent()
        advanceTimeBy(2_000)
        repeater.release()
        advanceUntilIdle()
        assertEquals(1, count)
    }

    @Test
    fun `pressing another key lets go of the first`() = runTest {
        val sent = mutableListOf<AwolCommand>()
        val repeater = KeyRepeater(backgroundScope, { sent += it; true }, startDelayMs = 400, everyMs = 150)
        repeater.press(AwolCommands.NAV_UP)
        runCurrent()
        advanceTimeBy(100)
        repeater.press(AwolCommands.NAV_RIGHT)
        runCurrent()
        advanceTimeBy(100)
        repeater.release()
        advanceUntilIdle()
        assertEquals(listOf(AwolCommands.NAV_UP, AwolCommands.NAV_RIGHT), sent)
    }
}
