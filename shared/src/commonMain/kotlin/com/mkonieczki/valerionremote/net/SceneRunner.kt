package com.mkonieczki.valerionremote.net

// Sends a scene's commands one at a time, each only after the last one's reply (the projector
// drops commands sent too fast), and sums up what happened in one message. A refusal is noted and
// the rest go on; a send that didn't go out or got no reply means the connection is in trouble,
// so the scene stops there. Cancellation (another scene, or a single key) just propagates.

sealed interface StepOutcome {
    data object Set : StepOutcome
    data class Refused(val message: String) : StepOutcome
    data object NoAnswer : StepOutcome
    data object NotSent : StepOutcome
}

data class SceneResult(val set: Int, val refused: List<String>, val interrupted: Boolean)

suspend fun runScene(plan: ScenePlan, step: suspend (AwolCommand) -> StepOutcome): SceneResult {
    var set = 0
    val refused = mutableListOf<String>()
    for (command in plan.commands) {
        when (val outcome = step(command)) {
            StepOutcome.Set -> set++
            is StepOutcome.Refused -> refused += outcome.message
            StepOutcome.NoAnswer, StepOutcome.NotSent -> return SceneResult(set, refused, interrupted = true)
        }
    }
    return SceneResult(set, refused, interrupted = false)
}

fun sceneMessage(name: String, skips: List<String>, result: SceneResult): String {
    if (result.interrupted) return "$name was interrupted. Tap it again to finish."
    if (result.set == 0 && skips.isEmpty() && result.refused.isEmpty()) return "$name has nothing to change for what's playing."
    val parts = buildList {
        add("$name: set ${result.set} setting${if (result.set == 1) "" else "s"}.")
        result.refused.forEach { add(if (it.endsWith(".")) it else "$it.") }
        addAll(skips)
    }
    return parts.joinToString(" ")
}
