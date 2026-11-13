package com.mkonieczki.valerionremote.net

import com.mkonieczki.valerionremote.ui.KEY_REPEAT_EVERY_MS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// The phone's volume buttons while VMote is in the background (Settings → Device volume buttons,
// VolumeKeysService). Android hands the presses over one at a time, with no "let go", so the
// pacing KeyRepeater does on screen is done here from the presses themselves.

/** The projector's volume scale (%3VOLM), as Volume presets take it. */
const val PROJECTOR_MAX_VOLUME = 100

/**
 * Sends VOL steps no closer together than [everyMs], like a held on-screen VOL key: a Visionmaster
 * Max takes steps closer than that as a held key and overshoots (see KeyRepeater). Presses that
 * arrive meanwhile collapse into one, the latest direction winning, so a held button's repeats (one
 * every 50 ms) step at the on-screen pace and at most one step lands after it's let go. [onSettled]
 * runs once no step has come for [everyMs], to read the volume back.
 */
class VolumeStepPacer(
    scope: CoroutineScope,
    private val send: suspend (up: Boolean) -> Boolean,
    private val onSettled: () -> Unit,
    private val everyMs: Long = KEY_REPEAT_EVERY_MS,
) {
    private val requests = Channel<Boolean>(Channel.CONFLATED)

    init {
        scope.launch {
            var next: Boolean? = null
            while (true) {
                val up = next ?: requests.receive()
                send(up)
                delay(everyMs)
                next = requests.tryReceive().getOrNull()
                if (next == null) onSettled()
            }
        }
    }

    fun request(up: Boolean) {
        requests.trySend(up)
    }
}

enum class VolumeKeysAction { Start, Stop, Leave }

/**
 * Whether the volume buttons should be the projector's while VMote is in the background: switched
 * on, connected, the projector on, and not stopped from the notification since VMote was last
 * opened. Unknown and Waking are a moment's doubt (reopening, Power On): they leave things as they are.
 */
fun volumeKeysAction(
    enabled: Boolean,
    connected: Boolean,
    availability: ProjectorAvailability,
    stoppedByUser: Boolean,
): VolumeKeysAction = when {
    !enabled || !connected || stoppedByUser -> VolumeKeysAction.Stop
    availability == ProjectorAvailability.On -> VolumeKeysAction.Start
    availability == ProjectorAvailability.Unknown || availability == ProjectorAvailability.Waking -> VolumeKeysAction.Leave
    else -> VolumeKeysAction.Stop
}

/** How long a dragged volume slider must rest before its level is sent (one %3VOLM set per drag). */
const val SLIDER_REST_MS = 400L

/**
 * What a %3VOLM [reading] at [nowMs] says about the slider level [sent] at [sentAtMs] (elapsed-realtime
 * ms): null while it may still be the old level or the projector's echo ([ECHO_WINDOW_MS]); after
 * that, true if it isn't the level sent, meaning the sound goes to a receiver (see RECEIVER_MESSAGE),
 * where a set only steps it down.
 */
fun sliderSetMissed(sent: Int, sentAtMs: Long, reading: Int, nowMs: Long): Boolean? =
    if (nowMs - sentAtMs < ECHO_WINDOW_MS) null else reading != sent

/** A %3VOLM reading as a level, or null if it isn't one. */
fun volumeLevel(reading: String): Int? = reading.trim().toIntOrNull()?.takeIf { it in 0..PROJECTOR_MAX_VOLUME }
