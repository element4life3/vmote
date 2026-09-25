package com.mkonieczki.valerionremote.net

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

// currentTime is still marked experimental in kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class RetryTest {

    @Test
    fun `retries IO failures until the block succeeds`() = runTest {
        // The projector's network comes up ~1.7s after a wake packet; the first attempts fail.
        var attempts = 0
        val result = retryOnIoError(windowMs = 15_000, intervalMs = 500, now = { currentTime }) {
            attempts++
            if (attempts < 4) throw IOException("not awake yet")
            "sent"
        }

        assertEquals("sent", result)
        assertEquals(4, attempts)
        assertEquals(1_500L, currentTime)  // three waits of 500ms between four attempts
    }

    @Test
    fun `gives up after the window and rethrows the last failure`() = runTest {
        var attempts = 0
        val error = runCatching {
            retryOnIoError(windowMs = 2_000, intervalMs = 500, now = { currentTime }) {
                attempts++
                throw IOException("attempt $attempts")
            }
        }.exceptionOrNull()

        assertTrue("was $error", error is IOException)
        assertEquals("attempt $attempts", error?.message)
        // Attempts at 0, 500, 1000, 1500 and 2000ms; nothing starts after the window closes.
        assertEquals(5, attempts)
    }

    @Test
    fun `does not retry failures that aren't IO errors`() = runTest {
        var attempts = 0
        val error = runCatching {
            retryOnIoError(windowMs = 15_000, intervalMs = 500, now = { currentTime }) {
                attempts++
                throw IllegalStateException("bug, not a network problem")
            }
        }.exceptionOrNull()

        assertTrue("was $error", error is IllegalStateException)
        assertEquals(1, attempts)
    }

    @Test
    fun `a failure it's told to give up on is rethrown at once`() = runTest {
        // A projector that wants its security code won't stop asking for one: retrying for the
        // whole window only delays saying so.
        var attempts = 0
        val error = runCatching {
            retryOnIoError(
                windowMs = 22_000,
                intervalMs = 1_000,
                now = { currentTime },
                giveUpOn = { it is ProjectorSecurityCodeNeededException },
            ) {
                attempts++
                throw ProjectorSecurityCodeNeededException()
            }
        }.exceptionOrNull()

        assertTrue("was $error", error is ProjectorSecurityCodeNeededException)
        assertEquals(1, attempts)
        assertEquals(0L, currentTime)
    }
}
