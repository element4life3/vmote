package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BackgroundVolumeKeysTest {

    @Test
    fun `a tap sends one step at once, then reads the volume once it settles`() = runTest {
        val log = mutableListOf<String>()
        val pacer = VolumeStepPacer(backgroundScope, { log += "step $it @$currentTime"; true }, { log += "settled @$currentTime" }, everyMs = 400)
        pacer.request(up = true)
        advanceTimeBy(5_000)
        assertEquals(listOf("step true @0", "settled @400"), log)
    }

    @Test
    fun `a held button's repeats are paced, and at most one lands after letting go`() = runTest {
        val at = mutableListOf<Long>()
        val pacer = VolumeStepPacer(backgroundScope, { at += currentTime; true }, {}, everyMs = 400)
        // Android repeats a held volume button every 50 ms after the first half second.
        pacer.request(up = false)
        runCurrent()
        advanceTimeBy(500)
        repeat(12) { pacer.request(up = false); advanceTimeBy(50) }
        advanceTimeBy(5_000)
        assertEquals(listOf(0L, 500L, 900L, 1300L), at)
    }

    @Test
    fun `two quick taps both count`() = runTest {
        val sent = mutableListOf<Boolean>()
        val pacer = VolumeStepPacer(backgroundScope, { sent += it; true }, {}, everyMs = 400)
        pacer.request(up = true)
        runCurrent()
        advanceTimeBy(100)
        pacer.request(up = true)
        advanceTimeBy(5_000)
        assertEquals(listOf(true, true), sent)
    }

    @Test
    fun `the latest direction wins while a step is in flight`() = runTest {
        val sent = mutableListOf<Boolean>()
        val pacer = VolumeStepPacer(backgroundScope, { sent += it; delay(100); true }, {}, everyMs = 400)
        pacer.request(up = true)
        runCurrent()
        pacer.request(up = true)
        pacer.request(up = false)
        advanceTimeBy(5_000)
        assertEquals(listOf(true, false), sent)
    }

    @Test
    fun `runs only while switched on, connected and the projector is on`() {
        val on = ProjectorAvailability.On
        assertEquals(VolumeKeysAction.Start, volumeKeysAction(enabled = true, connected = true, on, stoppedByUser = false))
        assertEquals(VolumeKeysAction.Stop, volumeKeysAction(enabled = false, connected = true, on, stoppedByUser = false))
        assertEquals(VolumeKeysAction.Stop, volumeKeysAction(enabled = true, connected = false, on, stoppedByUser = false))
        assertEquals(VolumeKeysAction.Stop, volumeKeysAction(enabled = true, connected = true, on, stoppedByUser = true))
        assertEquals(VolumeKeysAction.Stop, volumeKeysAction(enabled = true, connected = true, ProjectorAvailability.Off, stoppedByUser = false))
        assertEquals(VolumeKeysAction.Stop, volumeKeysAction(enabled = true, connected = true, ProjectorAvailability.NoNetwork, stoppedByUser = false))
    }

    @Test
    fun `not knowing yet changes nothing, so the notification doesn't flicker on reopening`() {
        for (unsure in listOf(ProjectorAvailability.Unknown, ProjectorAvailability.Waking)) {
            assertEquals(VolumeKeysAction.Leave, volumeKeysAction(enabled = true, connected = true, unsure, stoppedByUser = false))
        }
    }

    @Test
    fun `volume readings`() {
        assertEquals(20, volumeLevel("20"))
        assertEquals(100, volumeLevel(" 100 "))
        assertEquals(null, volumeLevel("ERR2"))
        assertEquals(null, volumeLevel("101"))
    }

    @Test
    fun `a slider set is judged only after the echo window`() {
        assertEquals(null, sliderSetMissed(sent = 40, sentAtMs = 0, reading = 40, nowMs = 300))
        assertEquals(null, sliderSetMissed(sent = 40, sentAtMs = 0, reading = 22, nowMs = 300))
        assertEquals(false, sliderSetMissed(sent = 40, sentAtMs = 0, reading = 40, nowMs = 1_000))
        assertEquals(true, sliderSetMissed(sent = 40, sentAtMs = 0, reading = 22, nowMs = 1_200))
    }
}
