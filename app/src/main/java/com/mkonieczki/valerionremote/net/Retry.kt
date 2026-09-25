package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.delay
import java.io.IOException

/**
 * Runs [block], retrying every [intervalMs] while it fails with an IOException, for as long as
 * the next attempt would still start within [windowMs] of the first. The window is measured on
 * [now], not by counting attempts, because a single attempt against a sleeping projector can
 * take seconds on its own. Other exceptions, and IOExceptions [giveUpOn] picks out (retrying
 * can't fix them), propagate immediately; after the window, the last IOException is rethrown.
 */
suspend fun <T> retryOnIoError(
    windowMs: Long,
    intervalMs: Long,
    now: () -> Long = System::currentTimeMillis,
    giveUpOn: (IOException) -> Boolean = { false },
    block: suspend () -> T
): T {
    val start = now()
    while (true) {
        try {
            return block()
        } catch (e: IOException) {
            if (giveUpOn(e) || now() - start + intervalMs > windowMs) throw e
        }
        delay(intervalMs)
    }
}
