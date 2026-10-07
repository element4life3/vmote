package com.mkonieczki.valerionremote.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Which keys are being held right now. Plain bookkeeping (no Compose) so it can be unit tested;
 * [SwipeLock] wraps it in Compose state. Holding twice or letting go of a key that isn't held is
 * harmless, so a press and a dispose that both let go can't unbalance it.
 */
internal class HeldKeys {
    private val owners = mutableSetOf<Any>()

    val any: Boolean get() = owners.isNotEmpty()

    fun hold(owner: Any) {
        owners += owner
    }

    fun letGo(owner: Any) {
        owners -= owner
    }
}

/**
 * Turns the tab swipe off while a hold-to-repeat key (D-pad arrow, volume) is held down.
 *
 * The pager only takes a drag once the finger has moved past the touch slop (~8dp), which a held
 * finger easily drifts — and a drag it takes would cancel the key's press (so its repeat). Once a
 * key's press has registered, `MainTabsScaffold` stops the pager listening for drags at all, so a
 * held key keeps repeating until the finger lifts or slides off the key (both of which release it).
 * Before the press registers (the tap delay inside a scrollable), a fast sideways flick is still a
 * swipe, and the key never fires.
 */
class SwipeLock {
    private val held = HeldKeys()

    /** Whether a key is held: the pager's swiping is off while this is true. */
    var locked by mutableStateOf(false)
        private set

    fun hold(owner: Any) {
        held.hold(owner)
        locked = held.any
    }

    fun letGo(owner: Any) {
        held.letGo(owner)
        locked = held.any
    }
}

/** The tab pager's [SwipeLock]; outside the pager (e.g. previews) a lock nothing reads. */
val LocalSwipeLock = staticCompositionLocalOf { SwipeLock() }
