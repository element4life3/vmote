package com.mkonieczki.valerionremote.ui

import com.mkonieczki.valerionremote.net.AwolCommand
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// How long a key must be held before it starts repeating, and the gap between repeats after that.
// Measured on a Visionmaster Max (2026-10-05) with volume: presses 150-250 ms apart are taken as a
// held key and accelerate (8 presses moved it 12-14 steps) and keep landing ~1.2 s after letting
// go; 400 ms apart they stop the moment the key is let go. Slower, but no overshoot.
const val KEY_REPEAT_START_MS = 400L
const val KEY_REPEAT_EVERY_MS = 400L

/**
 * Press-and-hold repeat for the D-pad arrows and volume (AWOL Link only has single presses).
 * [press] sends once at once, then, while held, again after [startDelayMs] and every [everyMs].
 * Each repeat waits for the previous [send] to finish, so a slow projector never builds up a
 * queue that keeps moving the lens after the key is let go; at most the press in flight lands
 * after [release]. A failed send stops the repeat (the failure has its own message).
 */
class KeyRepeater(
    private val scope: CoroutineScope,
    private val send: suspend (AwolCommand) -> Boolean,
    private val startDelayMs: Long = KEY_REPEAT_START_MS,
    private val everyMs: Long = KEY_REPEAT_EVERY_MS,
) {
    // Completes when the held key is let go; replaced on every press.
    private var held: CompletableDeferred<Unit>? = null

    fun press(command: AwolCommand) {
        release()
        val released = CompletableDeferred<Unit>().also { held = it }
        scope.launch {
            if (!send(command)) return@launch
            var wait = startDelayMs
            // A send is never cancelled mid-write; only the wait between presses is cut short.
            while (withTimeoutOrNull(wait) { released.await() } == null) {
                if (!send(command)) return@launch
                wait = everyMs
            }
        }
    }

    fun release() {
        held?.complete(Unit)
        held = null
    }
}
