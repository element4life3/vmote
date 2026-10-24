package com.mkonieczki.valerionremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsNewTest {
    private val r14 = WhatsNewRelease(14, "1.12", emptyList())
    private val r16 = WhatsNewRelease(16, "1.14", emptyList())
    private val releases = listOf(r14, r16)

    @Test
    fun `an update to a release with an entry shows it once`() {
        assertEquals(r14, whatsNewToShow(releases, currentVersion = 14, lastSeen = null, freshInstall = false))
        assertEquals(null, whatsNewToShow(releases, currentVersion = 14, lastSeen = 14, freshInstall = false))
    }

    @Test
    fun `a fresh install shows nothing`() {
        assertEquals(null, whatsNewToShow(releases, currentVersion = 14, lastSeen = null, freshInstall = true))
    }

    @Test
    fun `a release without an entry shows nothing new`() {
        assertEquals(null, whatsNewToShow(releases, currentVersion = 15, lastSeen = 14, freshInstall = false))
    }

    @Test
    fun `skipping releases shows the newest entry`() {
        assertEquals(r16, whatsNewToShow(releases, currentVersion = 17, lastSeen = 13, freshInstall = false))
    }

    @Test
    fun `entries for later versions wait`() {
        assertEquals(null, whatsNewToShow(releases, currentVersion = 13, lastSeen = null, freshInstall = false))
    }
}
