package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.advanceUntilIdle
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SceneRunnerTest {
    private val plan = ScenePlan(
        listOf(AwolCommand("%3PICT Sports", "Sports"), AwolCommand("%3CLTP 0", "CLTP"), AwolCommand("%3MOTN 5", "MOTN")),
        listOf(SKIP_ASPECT),
    )

    @Test
    fun `every step set`() = runTest {
        val sent = mutableListOf<String>()
        val result = runScene(plan) { sent += it.code; StepOutcome.Set }
        assertEquals(listOf("%3PICT Sports", "%3CLTP 0", "%3MOTN 5"), sent)
        assertEquals(SceneResult(3, emptyList(), interrupted = false), result)
        assertEquals("Sports: set 3 settings. Skipped aspect ratio (HDMI only).", sceneMessage("Sports", plan.skips, result))
    }

    @Test
    fun `a refusal is reported and the rest continue`() = runTest {
        val result = runScene(plan) { if (it.code == "%3CLTP 0") StepOutcome.Refused(COLOR_TEMPERATURE_LANGUAGE_MESSAGE) else StepOutcome.Set }
        assertEquals(SceneResult(2, listOf(COLOR_TEMPERATURE_LANGUAGE_MESSAGE), interrupted = false), result)
        assertEquals(
            "Sports: set 2 settings. $COLOR_TEMPERATURE_LANGUAGE_MESSAGE. Skipped aspect ratio (HDMI only).",
            sceneMessage("Sports", plan.skips, result),
        )
    }

    @Test
    fun `no answer or not sent stops the scene`() = runTest {
        val sent = mutableListOf<String>()
        val result = runScene(plan) { sent += it.code; if (it.code == "%3CLTP 0") StepOutcome.NoAnswer else StepOutcome.Set }
        assertEquals(listOf("%3PICT Sports", "%3CLTP 0"), sent)
        assertEquals(true, result.interrupted)
        assertEquals("Sports was interrupted. Tap it again to finish.", sceneMessage("Sports", plan.skips, result))
        assertEquals(true, runScene(plan) { StepOutcome.NotSent }.interrupted)
    }

    @Test
    fun `one setting, and nothing for what's playing`() {
        assertEquals("Movie night: set 1 setting.", sceneMessage("Movie night", emptyList(), SceneResult(1, emptyList(), false)))
        assertEquals("DV has nothing to change for what's playing.", sceneMessage("DV", emptyList(), SceneResult(0, emptyList(), false)))
        assertEquals("Game: set 0 settings. $SKIP_GAME", sceneMessage("Game", listOf(SKIP_GAME), SceneResult(0, emptyList(), false)))
    }

    @Test
    fun `a cancelled run reports nothing`() = runTest {
        var finished = false
        val job = launch {
            runScene(plan) { if (it.code == "%3CLTP 0") awaitCancellation() else StepOutcome.Set }
            finished = true
        }
        advanceUntilIdle()
        job.cancel()
        advanceUntilIdle()
        assertEquals(false, finished)
    }
}
